package com.santosediego.donorregistry.auth.services;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BooleanSupplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.santosediego.donorregistry.auth.services.exceptions.PasswordChangeBlockedException;
import com.santosediego.donorregistry.auth.services.exceptions.WrongCurrentPasswordException;

/**
 * Limits wrong current passwords in the password change, per account (the id comes from the
 * session, so the limit holds from any address): after 5, a lock of 1 minute, doubling on each new
 * lock up to 15. A right current password forgets the account. Its own counters: the login limit
 * is another object and never sees these attempts. Kept in memory: a restart resets it.
 */
public class PasswordChangeAttemptLimiter {

	public static final int MAX_ATTEMPTS = 5;

	private static final Logger LOG = LoggerFactory.getLogger(PasswordChangeAttemptLimiter.class);

	private static final Duration FIRST_LOCK = Duration.ofMinutes(1);
	private static final Duration LONGEST_LOCK = Duration.ofMinutes(15);

	private final Clock clock;

	// Guarded by this; one entry per account that has failed, so at most one with a single administrator
	private final Map<Long, Entry> accounts = new HashMap<>();

	public PasswordChangeAttemptLimiter(Clock clock) {
		this.clock = clock;
	}

	/**
	 * Runs the check, unless the account is locked, and counts the result. synchronized because
	 * "is it locked?", the check and the count must be one step for requests arriving together.
	 *
	 * @throws WrongCurrentPasswordException the check failed
	 * @throws PasswordChangeBlockedException the account is locked, or this failure locked it
	 */
	public synchronized void attempt(Long accountId, BooleanSupplier isRight) {
		Entry entry = accounts.computeIfAbsent(accountId, id -> new Entry());
		Instant now = clock.instant();
		if (entry.lockedUntil != null && now.isBefore(entry.lockedUntil)) {
			throw new PasswordChangeBlockedException(entry.remainingLock(now));
		}
		entry.lockedUntil = null;

		if (isRight.getAsBoolean()) {
			accounts.remove(accountId);
			return;
		}

		entry.failures++;
		if (entry.failures < MAX_ATTEMPTS) {
			throw new WrongCurrentPasswordException();
		}
		entry.failures = 0;
		entry.lockDuration = nextLockDuration(entry.lockDuration);
		entry.lockedUntil = now.plus(entry.lockDuration);
		LOG.warn("Password change blocked for account id={} for {} minutes.", accountId,
				entry.lockDuration.toMinutes());
		throw new PasswordChangeBlockedException(entry.lockDuration);
	}

	private static Duration nextLockDuration(Duration last) {
		if (last == null) {
			return FIRST_LOCK;
		}
		Duration doubled = last.multipliedBy(2);
		return doubled.compareTo(LONGEST_LOCK) < 0 ? doubled : LONGEST_LOCK;
	}

	private static final class Entry {

		private int failures;
		private Duration lockDuration; // of the current or the last lock; null while there was none
		private Instant lockedUntil; // null when not locked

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
