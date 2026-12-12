package com.santosediego.donorregistry.settings.services.exceptions;

/** There is no logo stored. */
public class LogoNotFoundException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public LogoNotFoundException() {
		super("Nenhum logo cadastrado.");
	}
}
