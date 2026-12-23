package com.santosediego.donorregistry.auth.services;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Limits failed attempts per client address: after 5, a lock of 1 minute, doubling on each new lock
 * up to 15. A successful attempt forgets the address. Each instance has its own counters: the login
 * and the recovery code each build one and never see the other's attempts. What a failure and a lock
 * throw, and what is logged when an address is locked, are given by whoever builds it.
 *
 * Kept in memory, for a bounded number of addresses. A locked address is never dropped; when every
 * slot is locked, a new address is checked without being counted.
 */
public class AddressAttemptLimiter {

	public static final int MAX_ATTEMPTS = 5;
	public static final int MAX_ADDRESSES = 10_000;

	private static final Duration FIRST_LOCK = Duration.ofMinutes(1);
	private static final Duration LONGEST_LOCK = Duration.ofMinutes(15);
	private static final Duration IDLE_EXPIRY = Duration.ofHours(24);

	private final Clock clock;
	private final int maxAddresses;
	private final Supplier<? extends RuntimeException> failed;
	private final Function<Duration, ? extends RuntimeException> blocked;
	private final BiConsumer<String, Duration> onLock;

	// Guarded by synchronized (addresses), as are Entry.inUse and Entry.lastSeen
	private final Map<String, Entry> addresses = new HashMap<>();

	/**
	 * @param failed the exception of a failed check that did not lock the address
	 * @param blocked the exception of a locked address, given the time left
	 * @param onLock called with the address key and the lock duration when a failure locks it (the log line)
	 */
	public AddressAttemptLimiter(Clock clock, int maxAddresses, Supplier<? extends RuntimeException> failed,
			Function<Duration, ? extends RuntimeException> blocked, BiConsumer<String, Duration> onLock) {
		this.clock = clock;
		this.maxAddresses = maxAddresses;
		this.failed = failed;
		this.blocked = blocked;
		this.onLock = onLock;
	}

	/**
	 * Runs the check, unless the address is locked, and counts the result. An empty result is a
	 * failed attempt. "Is it locked?", the check and the count are one step for each address,
	 * so requests arriving together cannot all pass before any failure is counted.
	 *
	 * @throws RuntimeException the "failed" exception when the check failed; the "blocked" one when
	 *         the address is locked, or this failure locked it
	 */
	public <T> T attempt(String remoteAddress, Supplier<Optional<T>> check) {
		String key = ClientAddress.key(remoteAddress);
		Entry entry = acquire(key);
		if (entry == null) {
			return check.get().orElseThrow(failed);
		}
		try {
			synchronized (entry) {
				return attempt(key, entry, check);
			}
		} finally {
			release(entry);
		}
	}

	private <T> T attempt(String key, Entry entry, Supplier<Optional<T>> check) {
		Instant now = clock.instant();
		if (entry.isLocked(now)) {
			throw blocked.apply(entry.remainingLock(now));
		}
		entry.lockedUntil = null;

		Optional<T> result = check.get();
		if (result.isPresent()) {
			entry.failures = 0;
			entry.lockDuration = null;
			return result.get();
		}

		entry.failures++;
		if (entry.failures < MAX_ATTEMPTS) {
			throw failed.get();
		}
		entry.failures = 0;
		entry.lockDuration = nextLockDuration(entry.lockDuration);
		entry.lockedUntil = now.plus(entry.lockDuration);
		onLock.accept(key, entry.lockDuration);
		throw blocked.apply(entry.lockDuration);
	}

	// Null when there is no room: every slot is locked or being checked right now
	private Entry acquire(String key) {
		synchronized (addresses) {
			Instant now = clock.instant();
			Entry entry = addresses.get(key);
			if (entry != null && entry.inUse == 0 && entry.isIdle(now)) {
				addresses.remove(key);
				entry = null;
			}
			if (entry == null) {
				if (addresses.size() >= maxAddresses && !makeRoom(now)) {
					return null;
				}
				entry = new Entry();
				addresses.put(key, entry);
			}
			entry.inUse++;
			entry.lastSeen = now;
			return entry;
		}
	}

	private void release(Entry entry) {
		synchronized (addresses) {
			entry.inUse--;
		}
	}

	// Idle addresses go first; if none, the one not seen for the longest among those that may go
	private boolean makeRoom(Instant now) {
		addresses.values().removeIf(e -> e.inUse == 0 && e.isIdle(now));
		if (addresses.size() < maxAddresses) {
			return true;
		}
		Optional<String> oldest = addresses.entrySet().stream()
				.filter(e -> e.getValue().inUse == 0 && !e.getValue().isLocked(now))
				.min(Comparator.comparing(e -> e.getValue().lastSeen))
				.map(Map.Entry::getKey);
		oldest.ifPresent(addresses::remove);
		return oldest.isPresent();
	}

	private static Duration nextLockDuration(Duration last) {
		if (last == null) {
			return FIRST_LOCK;
		}
		Duration doubled = last.multipliedBy(2);
		return doubled.compareTo(LONGEST_LOCK) < 0 ? doubled : LONGEST_LOCK;
	}

	private static final class Entry {

		private int inUse;
		private Instant lastSeen;

		private int failures;
		private volatile Duration lockDuration; // of the current or the last lock; null while there was none
		private volatile Instant lockedUntil; // null when not locked

		private boolean isLocked(Instant now) {
			Instant until = lockedUntil;
			return until != null && now.isBefore(until);
		}

		private boolean isIdle(Instant now) {
			return !isLocked(now) && !now.isBefore(lastSeen.plus(IDLE_EXPIRY));
		}

		// A lock never lasts longer than its duration: if the clock went back, it starts again from now
		private Duration remainingLock(Instant now) {
			Duration remaining = Duration.between(now, lockedUntil);
			if (remaining.compareTo(lockDuration) > 0) {
				lockedUntil = now.plus(lockDuration);
				return lockDuration;
			}
			return remaining;
		}
	}
}
