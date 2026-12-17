package com.santosediego.donorregistry.backup.services.exceptions;

/** The backup was made by a newer version. The message never carries a value taken from the file. */
public class BackupVersionTooNewException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public BackupVersionTooNewException() {
		super("The backup was made by a newer version.");
	}
}
