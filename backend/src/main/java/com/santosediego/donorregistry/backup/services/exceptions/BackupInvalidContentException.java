package com.santosediego.donorregistry.backup.services.exceptions;

import java.util.List;

/**
 * The file was decrypted but what is inside is not acceptable: broken structure, counts that do not
 * match, or rows the rules of the system refuse. The messages say which record (its position) and which
 * rule, never the value.
 */
public class BackupInvalidContentException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	private final transient List<String> problems;

	public BackupInvalidContentException(List<String> problems) {
		super("The backup content is not acceptable.");
		this.problems = List.copyOf(problems);
	}

	public BackupInvalidContentException(String problem) {
		this(List.of(problem));
	}

	public List<String> getProblems() {
		return problems;
	}
}
