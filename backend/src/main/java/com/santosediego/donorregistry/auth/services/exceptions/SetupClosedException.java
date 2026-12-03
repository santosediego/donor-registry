package com.santosediego.donorregistry.auth.services.exceptions;

/**
 * First use is not available: there is already an administrator, or no setup code is loaded. Both
 * cases are the same on purpose, so that the answer says nothing about which one it is.
 */
public class SetupClosedException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public SetupClosedException() {
		super("First use is closed.");
	}
}
