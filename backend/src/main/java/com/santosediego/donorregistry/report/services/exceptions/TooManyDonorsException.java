package com.santosediego.donorregistry.report.services.exceptions;

import com.santosediego.donorregistry.report.services.ReportLimits;

/** A search has more results than a report accepts. The message carries no data of any donor. */
public class TooManyDonorsException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public TooManyDonorsException() {
		super("A busca tem mais de " + ReportLimits.MAX_DONORS + " doadores. Refine a busca: o relatório aceita até "
				+ ReportLimits.MAX_DONORS + ".");
	}
}
