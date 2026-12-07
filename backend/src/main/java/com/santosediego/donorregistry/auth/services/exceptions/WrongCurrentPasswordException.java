package com.santosediego.donorregistry.auth.services.exceptions;

/** The current password typed to change the password is wrong. Carries no password. */
public class WrongCurrentPasswordException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public WrongCurrentPasswordException() {
		super("Wrong current password.");
	}
}
