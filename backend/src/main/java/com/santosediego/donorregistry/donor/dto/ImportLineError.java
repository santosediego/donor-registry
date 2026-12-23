package com.santosediego.donorregistry.donor.dto;

/**
 * One problem of the CSV import. line is the physical line of the file where the record starts (the
 * header is line 1); column is the header name, or null when the problem is the whole line.
 */
public record ImportLineError(long line, String column, String message) {

	// A message may quote the value of a cell: it must not reach a log
	@Override
	public String toString() {
		return "ImportLineError[line=" + line + ", column=" + column + "]";
	}
}
