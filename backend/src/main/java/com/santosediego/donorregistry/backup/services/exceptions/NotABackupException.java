package com.santosediego.donorregistry.backup.services.exceptions;

/** The file is not a backup, or its header is not acceptable. The message never carries a value taken from the file. */
public class NotABackupException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public NotABackupException() {
		super("The file is not a backup, or its header is not acceptable.");
	}
}
