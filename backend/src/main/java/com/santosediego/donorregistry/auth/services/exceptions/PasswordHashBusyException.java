package com.santosediego.donorregistry.auth.services.exceptions;

import java.time.Duration;

/**
 * No slot to hash or verify a password within the maximum wait. Nothing was checked, so it is not a
 * failed attempt. Not an IllegalStateException on purpose: PasswordHasher reads that one as a
 * malformed hash.
 */
public class PasswordHashBusyException extends RuntimeException {

	private final Duration retryAfter;

	public PasswordHashBusyException(Duration retryAfter) {
		super("No password hashing slot available.");
		this.retryAfter = retryAfter;
	}

	public Duration getRetryAfter() {
		return retryAfter;
	}
}
