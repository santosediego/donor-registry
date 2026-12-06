package com.santosediego.donorregistry.auth.services.exceptions;

/**
 * A protected route was called without a valid login. It does not say why (no cookie, unknown
 * cookie, expired or ended session): the answer is the same for all of them.
 */
public class NotAuthenticatedException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public NotAuthenticatedException() {
		super("Authentication required.");
	}
}
