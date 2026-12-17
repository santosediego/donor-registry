package com.santosediego.donorregistry.backup.services.exceptions;

import java.util.List;

/** The password of the backup (or its confirmation) is not accepted. The messages never repeat what was typed. */
public class BackupPasswordException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	/** One message for one field of the request. */
	public record FieldError(String field, String message) implements java.io.Serializable {
	}

	private final transient List<FieldError> errors;

	public BackupPasswordException(List<FieldError> errors) {
		super("The backup password is not accepted.");
		this.errors = List.copyOf(errors);
	}

	public List<FieldError> getErrors() {
		return errors;
	}
}
