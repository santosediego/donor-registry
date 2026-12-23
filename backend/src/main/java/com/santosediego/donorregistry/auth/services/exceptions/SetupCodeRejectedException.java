package com.santosediego.donorregistry.auth.services.exceptions;

/** The typed setup code is wrong. Carries how many attempts remain, never what was typed. */
public class SetupCodeRejectedException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	private final int attemptsLeft;

	public SetupCodeRejectedException(int attemptsLeft) {
		super("Wrong setup code.");
		this.attemptsLeft = attemptsLeft;
	}

	public int getAttemptsLeft() {
		return attemptsLeft;
	}
}
