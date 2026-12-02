package com.santosediego.donorregistry.auth.services.exceptions;

/**
 * SETUP_CODE is not a well formed code. It has no value and no cause on purpose: what was typed
 * must not reach the log. The message is shown to whoever starts the application.
 */
public class InvalidSetupCodeException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public InvalidSetupCodeException() {
		super("SETUP_CODE inválido: use 8 caracteres no formato XXXX-XXXX, sem 0, O, 1, I ou L.");
	}
}
