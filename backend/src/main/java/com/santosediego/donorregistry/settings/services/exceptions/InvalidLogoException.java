package com.santosediego.donorregistry.settings.services.exceptions;

/**
 * The file sent as logo was refused. The message is shown to the user: it must never carry the file
 * name or any of its content. No cause is kept for the same reason.
 */
public class InvalidLogoException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public InvalidLogoException(String message) {
		super(message);
	}
}
