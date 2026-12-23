package com.santosediego.donorregistry.donor.services.exceptions;

/** The CSV file as a whole is refused. The message never carries content of the file. */
public class InvalidImportFileException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public InvalidImportFileException(String message) {
		super(message);
	}
}
