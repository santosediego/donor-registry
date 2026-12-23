package com.santosediego.donorregistry.auth.services.exceptions;

import java.time.Duration;

/** Too many wrong setup codes: nothing is checked until the lock ends. */
public class SetupCodeBlockedException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	private final transient Duration retryAfter;

	public SetupCodeBlockedException(Duration retryAfter) {
		super("Setup code check is blocked.");
		this.retryAfter = retryAfter;
	}

	public Duration getRetryAfter() {
		return retryAfter;
	}
}
