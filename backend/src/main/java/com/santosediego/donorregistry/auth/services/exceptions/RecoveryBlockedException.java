package com.santosediego.donorregistry.auth.services.exceptions;

import java.time.Duration;

/** Too many wrong recovery codes from one address: nothing from it is checked until the lock ends. */
public class RecoveryBlockedException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	private final transient Duration retryAfter;

	public RecoveryBlockedException(Duration retryAfter) {
		super("Recovery is blocked.");
		this.retryAfter = retryAfter;
	}

	public Duration getRetryAfter() {
		return retryAfter;
	}
}
