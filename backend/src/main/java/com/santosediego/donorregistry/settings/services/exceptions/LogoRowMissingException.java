package com.santosediego.donorregistry.settings.services.exceptions;

/**
 * The row the migration creates is gone: someone deleted it in the database. As with the settings
 * row, it is not recreated on purpose. The API answers the generic 500 and this message goes to the
 * log.
 */
public class LogoRowMissingException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public LogoRowMissingException() {
		super("The row of tb_entity_logo is missing. Recreate it with: "
				+ "INSERT INTO tb_entity_logo (created_at) VALUES (TIMESTAMP '1970-01-01 00:00:00' "
				+ "+ EXTRACT(EPOCH FROM CURRENT_TIMESTAMP) * INTERVAL '1' SECOND)");
	}
}
