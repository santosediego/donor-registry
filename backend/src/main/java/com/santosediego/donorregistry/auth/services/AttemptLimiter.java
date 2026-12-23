package com.santosediego.donorregistry.auth.services;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.function.BooleanSupplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Limits wrong attempts: after 5, a lock of 5 minutes, doubling on each new lock up to 1 hour.
 * A right attempt resets everything. One counter for whoever calls it (no per IP counting), kept
 * in memory: a restart resets it.
 */
public class AttemptLimiter {

	public static final int MAX_ATTEMPTS = 5;

	private static final Logger LOG = LoggerFactory.getLogger(AttemptLimiter.class);

	private static final Duration FIRST_LOCK = Duration.ofMinutes(5);
	private static final Duration LONGEST_LOCK = Duration.ofHours(1);

	private final Clock clock;

	private int wrongAttempts;
	private Duration lockDuration; // of the current or the last lock; null while there was none
	private Instant lockedUntil; // null when not locked

	public AttemptLimiter(Clock clock) {
		this.clock = clock;
	}

	/**
	 * Runs the check, unless locked, and counts the result. synchronized because "am I locked?",
	 * the check and the count must happen as one step: otherwise requests arriving together would
	 * all pass the first question before any of their errors was counted.
	 */
	public synchronized SetupCodeCheck attempt(BooleanSupplier isRight) {
		Instant now = clock.instant();
		if (lockedUntil != null && now.isBefore(lockedUntil)) {
			return new SetupCodeCheck.Blocked(remainingLock(now));
		}
		lockedUntil = null;

		if (isRight.getAsBoolean()) {
			wrongAttempts = 0;
			lockDuration = null;
			return new SetupCodeCheck.Accepted();
		}

		wrongAttempts++;
		if (wrongAttempts < MAX_ATTEMPTS) {
			return new SetupCodeCheck.Rejected(MAX_ATTEMPTS - wrongAttempts);
		}
		wrongAttempts = 0;
		lockDuration = nextLockDuration();
		lockedUntil = now.plus(lockDuration);
		LOG.warn("Setup code check blocked for {} minutes after {} wrong attempts.", lockDuration.toMinutes(),
				MAX_ATTEMPTS);
		return new SetupCodeCheck.Blocked(lockDuration);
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

	private Duration nextLockDuration() {
		if (lockDuration == null) {
			return FIRST_LOCK;
		}
		Duration doubled = lockDuration.multipliedBy(2);
		return doubled.compareTo(LONGEST_LOCK) < 0 ? doubled : LONGEST_LOCK;
	}
}
