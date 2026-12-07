package com.santosediego.donorregistry.auth.services.exceptions;

import java.time.Duration;

/** Too many wrong current passwords for one account: nothing is checked until the lock ends. */
public class PasswordChangeBlockedException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	private final transient Duration retryAfter;

	public PasswordChangeBlockedException(Duration retryAfter) {
		super("Password change is blocked.");
		this.retryAfter = retryAfter;
	}

	public Duration getRetryAfter() {
		return retryAfter;
	}
}
