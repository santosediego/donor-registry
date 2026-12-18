package com.santosediego.donorregistry.backup.services.exceptions;

/** Wrong password or altered file. The message never carries a value taken from the file. */
public class BackupDecryptionException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public BackupDecryptionException() {
		super("Wrong password or altered file.");
	}
}
