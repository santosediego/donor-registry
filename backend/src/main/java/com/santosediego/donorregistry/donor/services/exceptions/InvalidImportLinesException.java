package com.santosediego.donorregistry.donor.services.exceptions;

import java.util.List;

import com.santosediego.donorregistry.donor.dto.ImportLineError;

/** Some lines of the CSV are invalid, so nothing is imported. */
public class InvalidImportLinesException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	private final transient List<ImportLineError> errors;
	private final int total;

	/** errors: the first ones only; total: how many were found. */
	public InvalidImportLinesException(List<ImportLineError> errors, int total) {
		this.errors = errors;
		this.total = total;
	}

	public List<ImportLineError> getErrors() {
		return errors;
	}

	public int getTotal() {
		return total;
	}
}
