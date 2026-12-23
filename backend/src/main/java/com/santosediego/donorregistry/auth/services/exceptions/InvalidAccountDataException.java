package com.santosediego.donorregistry.auth.services.exceptions;

import java.util.ArrayList;
import java.util.List;

/**
 * The username or the password breaks a rule. Carries the rule messages, never the typed values.
 * The messages are kept apart by field, so that whoever shows them can say where each one belongs.
 */
public class InvalidAccountDataException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	private final transient List<String> usernameErrors;
	private final transient List<String> passwordErrors;

	public InvalidAccountDataException(List<String> usernameErrors, List<String> passwordErrors) {
		super("Dados da conta inválidos. " + String.join(" ", join(usernameErrors, passwordErrors)));
		this.usernameErrors = List.copyOf(usernameErrors);
		this.passwordErrors = List.copyOf(passwordErrors);
	}

	/** All the messages: the username ones first, then the password ones. */
	public List<String> getErrors() {
		return join(usernameErrors, passwordErrors);
	}

	public List<String> getUsernameErrors() {
		return usernameErrors;
	}

	public List<String> getPasswordErrors() {
		return passwordErrors;
	}

	private static List<String> join(List<String> first, List<String> second) {
		List<String> all = new ArrayList<>(first);
		all.addAll(second);
		return all;
	}
}
