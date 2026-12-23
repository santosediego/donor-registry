package com.santosediego.donorregistry.settings.services.exceptions;

/**
 * The row the migration creates is gone: someone deleted it in the database. It is not recreated
 * on purpose, so the loss does not go unnoticed. The API answers the generic 500 and this message
 * goes to the log.
 */
public class SettingsRowMissingException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public SettingsRowMissingException() {
		super("The row of tb_entity_settings is missing. Recreate it with: "
				+ "INSERT INTO tb_entity_settings (created_at) VALUES (TIMESTAMP '1970-01-01 00:00:00' "
				+ "+ EXTRACT(EPOCH FROM CURRENT_TIMESTAMP) * INTERVAL '1' SECOND)");
	}
}
