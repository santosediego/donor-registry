package com.santosediego.donorregistry.donor.services.exceptions;

/** A CPF of the file was registered by another request while the import was saving. */
public class ImportConflictException extends RuntimeException {

	private static final long serialVersionUID = 1L;
}
