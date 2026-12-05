package com.santosediego.donorregistry.auth.services.exceptions;

/** The login failed. It does not say whether the username or the password was wrong, and carries neither. */
public class InvalidCredentialsException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public InvalidCredentialsException() {
		super("Wrong username or password.");
	}
}
