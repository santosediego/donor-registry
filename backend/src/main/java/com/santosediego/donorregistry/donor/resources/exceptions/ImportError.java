package com.santosediego.donorregistry.donor.resources.exceptions;

import java.time.Instant;
import java.util.List;

import com.santosediego.donorregistry.donor.dto.ImportLineError;
import com.santosediego.donorregistry.resources.exceptions.StandardError;

/** StandardError plus the problems of the CSV import: the first ones and how many there are. */
public class ImportError extends StandardError {

	private static final long serialVersionUID = 1L;

	private final int totalErrors;
	private final transient List<ImportLineError> errors;

	public ImportError(Instant timestamp, Integer status, String error, String message, String path, int totalErrors,
			List<ImportLineError> errors) {
		super(timestamp, status, error, message, path);
		this.totalErrors = totalErrors;
		this.errors = errors;
	}

	public int getTotalErrors() {
		return totalErrors;
	}

	public List<ImportLineError> getErrors() {
		return errors;
	}
}
