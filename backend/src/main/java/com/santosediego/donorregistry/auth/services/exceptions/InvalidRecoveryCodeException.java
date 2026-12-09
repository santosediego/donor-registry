package com.santosediego.donorregistry.auth.services.exceptions;

/**
 * The recovery code was not accepted: wrong, malformed, missing, no code to compare with, or already
 * used by another request. One exception for all of them, and it carries nothing that was typed.
 */
public class InvalidRecoveryCodeException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public InvalidRecoveryCodeException() {
		super("Recovery code not accepted.");
	}
}
