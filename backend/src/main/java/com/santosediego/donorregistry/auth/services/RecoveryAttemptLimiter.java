package com.santosediego.donorregistry.auth.services;

import java.time.Clock;
import java.util.Optional;
import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.santosediego.donorregistry.auth.services.exceptions.InvalidRecoveryCodeException;
import com.santosediego.donorregistry.auth.services.exceptions.RecoveryBlockedException;

/**
 * Limits wrong recovery codes per client address, with the numbers of the login: after 5, a lock of
 * 1 minute, doubling on each new lock up to 15. Per address, not global, for the reason of the login:
 * with a single account, a global lock would let a stranger lock the administrator out. Its own
 * counters: the login limiter is another object and never sees these attempts.
 */
public class RecoveryAttemptLimiter {

	private static final Logger LOG = LoggerFactory.getLogger(RecoveryAttemptLimiter.class);

	private final AddressAttemptLimiter limiter;

	public RecoveryAttemptLimiter(Clock clock) {
		this.limiter = new AddressAttemptLimiter(clock, AddressAttemptLimiter.MAX_ADDRESSES,
				InvalidRecoveryCodeException::new, RecoveryBlockedException::new,
				(key, lock) -> LOG.warn("Recovery code blocked for address {} for {} minutes.", key,
						lock.toMinutes()));
	}

	/**
	 * Runs the check, unless the address is locked, and counts the result. An empty result is a
	 * wrong attempt.
	 *
	 * @throws InvalidRecoveryCodeException the check failed
	 * @throws RecoveryBlockedException the address is locked, or this failure locked it
	 */
	public <T> T attempt(String remoteAddress, Supplier<Optional<T>> check) {
		return limiter.attempt(remoteAddress, check);
	}
}
