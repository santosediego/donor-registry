package com.santosediego.donorregistry.backup.services.exceptions;

/** The data does not fit in a file that the restoration would accept. Nothing is sent. */
public class BackupTooLargeException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public BackupTooLargeException() {
		super("The backup is larger than the limit of the restoration.");
	}
}
