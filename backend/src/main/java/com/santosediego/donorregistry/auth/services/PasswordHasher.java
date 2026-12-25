package com.santosediego.donorregistry.auth.services;

import java.text.Normalizer;
import java.time.Duration;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.santosediego.donorregistry.auth.services.exceptions.PasswordHashBusyException;

/**
 * Hashes and verifies passwords with Argon2id. The only place where a password is normalized:
 * the same characters can arrive as different code points ("é" as one, or "e" plus an accent),
 * so every password becomes NFC before it is hashed, verified or measured.
 *
 * Each Argon2 uses about 19 MiB of heap, so only a few run at the same time: a call that needs the
 * algorithm waits for a slot and gives up with PasswordHashBusyException. What is refused without
 * the algorithm (no password, too long, unreadable hash) never takes a slot.
 */
public class PasswordHasher {

	private static final Logger LOG = LoggerFactory.getLogger(PasswordHasher.class);

	/** Longest password accepted, in code points, after normalization. */
	public static final int MAX_LENGTH = 128;

	private static final int DEFAULT_MAX_CONCURRENT = 2;
	private static final Duration DEFAULT_MAX_WAIT = Duration.ofSeconds(3);
	private static final long WARNING_INTERVAL_NANOS = Duration.ofSeconds(10).toNanos();

	// Argon2id work factor: OWASP minimum configuration (19 MiB, 2 iterations, parallelism 1)
	private static final int SALT_BYTES = 16;
	private static final int HASH_BYTES = 32;
	private static final int PARALLELISM = 1;
	private static final int MEMORY_KIB = 19_456;
	private static final int ITERATIONS = 2;

	private final PasswordEncoder encoder;
	private final Semaphore slots;
	private final Duration maxWait;
	private final long maxWaitNanos;
	private final LongSupplier nanoTime;

	// Guarded by this: the refusals not yet in the log, and when the last warning was written
	private long refusedSinceWarning;
	private Long lastWarningNanos;

	public PasswordHasher() {
		this(DEFAULT_MAX_CONCURRENT, DEFAULT_MAX_WAIT);
	}

	public PasswordHasher(int maxConcurrent, Duration maxWait) {
		this(maxConcurrent, maxWait, argon2(), System::nanoTime);
	}

	PasswordHasher(int maxConcurrent, Duration maxWait, PasswordEncoder encoder, LongSupplier nanoTime) {
		if (maxConcurrent < 1) {
			throw new IllegalArgumentException("app.password-hash.max-concurrent inválido: use 1 ou mais.");
		}
		if (maxWait == null || maxWait.isZero() || maxWait.isNegative()) {
			throw new IllegalArgumentException(
					"app.password-hash.max-wait inválido: use uma duração maior que zero, com unidade (ex.: 3s).");
		}
		this.encoder = encoder;
		this.slots = new Semaphore(maxConcurrent, true); // fair: first come, first served
		this.maxWait = maxWait;
		this.maxWaitNanos = maxWait.toNanos();
		this.nanoTime = nanoTime;
	}

	static PasswordEncoder argon2() {
		return new Argon2PasswordEncoder(SALT_BYTES, HASH_BYTES, PARALLELISM, MEMORY_KIB, ITERATIONS);
	}

	public static String normalize(String rawPassword) {
		return Normalizer.normalize(rawPassword, Normalizer.Form.NFC);
	}

	/** Returns a new salted hash. The error message never carries the password. */
	public String hash(String rawPassword) {
		String password = prepare(rawPassword);
		if (password == null) {
			throw new IllegalArgumentException(
					"The password to hash must have between 1 and " + MAX_LENGTH + " characters.");
		}
		return withSlot(() -> encoder.encode(password));
	}

	public boolean matches(String rawPassword, String passwordHash) {
		return matches(rawPassword, passwordHash, null);
	}

	/**
	 * False for a wrong password and also for a stored hash that cannot be read.
	 * accountId (may be null) only identifies the account in the warning about such a hash.
	 */
	public boolean matches(String rawPassword, String passwordHash, Long accountId) {
		String password = prepare(rawPassword);
		if (password == null || passwordHash == null) {
			return false;
		}
		if (!isReadable(passwordHash)) {
			warnMalformedHash(accountId);
			return false;
		}
		try {
			return withSlot(() -> encoder.matches(password, passwordHash));
		} catch (IllegalStateException // the final part is too short
				| UnsupportedOperationException e) { // unknown Argon2 version
			warnMalformedHash(accountId);
			return false;
		}
	}

	// The only way to the algorithm: the slot is given back whatever it does
	private <T> T withSlot(Supplier<T> algorithm) {
		acquireSlot();
		try {
			return algorithm.get();
		} finally {
			slots.release();
		}
	}

	private void acquireSlot() {
		boolean acquired = false;
		try {
			acquired = slots.tryAcquire(maxWaitNanos, TimeUnit.NANOSECONDS);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
		if (!acquired) {
			warnRefused();
			throw new PasswordHashBusyException(maxWait);
		}
	}

	// At most one warning per interval, with how many were refused since the one before
	private synchronized void warnRefused() {
		refusedSinceWarning++;
		long now = nanoTime.getAsLong();
		if (lastWarningNanos == null || now - lastWarningNanos >= WARNING_INTERVAL_NANOS) {
			LOG.warn("Password hashing is busy: {} request(s) refused since the last warning.", refusedSinceWarning);
			refusedSinceWarning = 0;
			lastWarningNanos = now;
		}
	}

	// For the tests of this package
	int waiting() {
		return slots.getQueueLength();
	}

	int freeSlots() {
		return slots.availablePermits();
	}

	Duration maxWait() {
		return maxWait;
	}

	// upgradeEncoding only decodes the hash. Asking it first matters: for these errors matches() would
	// handle some by itself (warning without the account id) and let others escape.
	private boolean isReadable(String passwordHash) {
		if (passwordHash.isEmpty()) {
			return false;
		}
		try {
			encoder.upgradeEncoding(passwordHash);
			return true;
		} catch (IllegalArgumentException // unexpected format or invalid base64
				| ArrayIndexOutOfBoundsException e) { // a part of the hash is missing
			return false;
		}
	}

	// No exception and no hash in the message: nothing taken from the hash goes to the log
	private static void warnMalformedHash(Long accountId) {
		LOG.warn("Malformed password hash; password rejected. Account id: {}", accountId);
	}

	// Normalized password, or null when it must not reach the algorithm (missing, empty or too long)
	private String prepare(String rawPassword) {
		if (rawPassword == null || rawPassword.isEmpty()) {
			return null;
		}
		String password = normalize(rawPassword);
		return password.codePointCount(0, password.length()) <= MAX_LENGTH ? password : null;
	}
}
