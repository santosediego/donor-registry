package com.santosediego.donorregistry.backup.services.exceptions;

/** The installation already has donors. */
public class InstallationHasDonorsException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public InstallationHasDonorsException() {
		super("The installation already has donors.");
	}
}
