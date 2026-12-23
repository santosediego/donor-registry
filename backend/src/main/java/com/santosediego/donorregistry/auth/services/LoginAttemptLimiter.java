package com.santosediego.donorregistry.auth.services;

import java.time.Clock;
import java.util.Optional;
import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.santosediego.donorregistry.auth.services.exceptions.InvalidCredentialsException;
import com.santosediego.donorregistry.auth.services.exceptions.LoginBlockedException;

/**
 * Limits failed logins per client address: after 5, a lock of 1 minute, doubling on each new lock
 * up to 15. A successful login forgets the address. There is no global or per account counter on
 * purpose: with a single account, it would let a stranger lock the administrator out.
 *
 * Kept in memory, for a bounded number of addresses. A locked address is never dropped; when every
 * slot is locked, a new address is checked without being counted. The counting itself is done by
 * AddressAttemptLimiter; this class gives it the login exceptions and log line.
 */
public class LoginAttemptLimiter {

	public static final int MAX_ATTEMPTS = AddressAttemptLimiter.MAX_ATTEMPTS;
	public static final int MAX_ADDRESSES = AddressAttemptLimiter.MAX_ADDRESSES;

	private static final Logger LOG = LoggerFactory.getLogger(LoginAttemptLimiter.class);

	private final AddressAttemptLimiter limiter;

	public LoginAttemptLimiter(Clock clock) {
		this(clock, MAX_ADDRESSES);
	}

	public LoginAttemptLimiter(Clock clock, int maxAddresses) {
		this.limiter = new AddressAttemptLimiter(clock, maxAddresses, InvalidCredentialsException::new,
				LoginBlockedException::new,
				(key, lock) -> LOG.warn("Login blocked for address {} for {} minutes.", key, lock.toMinutes()));
	}

	/**
	 * Runs the check, unless the address is locked, and counts the result. An empty result is a
	 * failed attempt. "Is it locked?", the check and the count are one step for each address,
	 * so requests arriving together cannot all pass before any failure is counted.
	 *
	 * @throws InvalidCredentialsException the check failed
	 * @throws LoginBlockedException the address is locked, or this failure locked it
	 */
	public <T> T attempt(String remoteAddress, Supplier<Optional<T>> check) {
		return limiter.attempt(remoteAddress, check);
	}
}
