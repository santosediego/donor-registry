package com.santosediego.donorregistry.donor.services.exceptions;

/**
 * The export failed after it started to write. No cause on purpose: the server log would print its
 * message, which could quote values of a row.
 */
public class ExportInterruptedException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public ExportInterruptedException() {
		super("The export was interrupted.");
	}
}
