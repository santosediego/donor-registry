package com.santosediego.donorregistry.services.exceptions;

/**
 * Text that comes from outside with the null character (U+0000). PostgreSQL cannot store it, so it
 * must be refused before it gets near the database. The message never carries the text.
 */
public class NullCharacterException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public NullCharacterException() {
		super("O texto enviado contém um caractere inválido (caractere nulo).");
	}
}
