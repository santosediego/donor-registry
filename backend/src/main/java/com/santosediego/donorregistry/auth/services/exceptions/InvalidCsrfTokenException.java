package com.santosediego.donorregistry.auth.services.exceptions;

/** A request that changes data came without the CSRF token, or with one that does not match its cookie. */
public class InvalidCsrfTokenException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public InvalidCsrfTokenException() {
		super("Missing or invalid CSRF token.");
	}
}
