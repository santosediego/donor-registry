package com.santosediego.donorregistry.auth.services.exceptions;

import java.util.List;

/** The new password breaks a rule. Carries the rule messages, never the typed values. */
public class InvalidNewPasswordException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	private final transient List<String> errors;

	public InvalidNewPasswordException(List<String> errors) {
		super("Nova senha inválida. " + String.join(" ", errors));
		this.errors = List.copyOf(errors);
	}

	public List<String> getErrors() {
		return errors;
	}
}
