package com.santosediego.donorregistry.resources.exceptions;

import java.time.Instant;

/** The error format plus how many attempts remain, for a wrong setup code. */
public class SetupCodeError extends StandardError {

	private static final long serialVersionUID = 1L;

	private Integer attemptsLeft;

	public SetupCodeError() {
	}

	public SetupCodeError(Instant timestamp, Integer status, String error, String message, String path,
			Integer attemptsLeft) {
		super(timestamp, status, error, message, path);
		this.attemptsLeft = attemptsLeft;
	}

	public Integer getAttemptsLeft() {
		return attemptsLeft;
	}

	public void setAttemptsLeft(Integer attemptsLeft) {
		this.attemptsLeft = attemptsLeft;
	}
}
