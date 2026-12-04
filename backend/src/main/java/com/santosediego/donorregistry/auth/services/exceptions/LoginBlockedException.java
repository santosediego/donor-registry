package com.santosediego.donorregistry.auth.services.exceptions;

import java.time.Duration;

/** Too many failed logins from one address: nothing from it is checked until the lock ends. */
public class LoginBlockedException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	private final transient Duration retryAfter;

	public LoginBlockedException(Duration retryAfter) {
		super("Login is blocked.");
		this.retryAfter = retryAfter;
	}

	public Duration getRetryAfter() {
		return retryAfter;
	}
}
