package com.santosediego.donorregistry.backup.services.exceptions;

/** The restore request is malformed. */
public class InvalidRestoreRequestException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public InvalidRestoreRequestException() {
		super("The restore request is malformed.");
	}
}
