package com.santosediego.donorregistry.auth.services.exceptions;

import java.io.IOException;
import java.nio.file.Path;

/**
 * The setup code file cannot be read, written or deleted. Carries the path, never the content.
 * The message is shown to whoever starts the application.
 */
public class SetupCodeStorageException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public SetupCodeStorageException(Path file, IOException cause) {
		super("Não foi possível acessar o arquivo do código de configuração: " + file.toAbsolutePath()
				+ ". Confira a pasta de dados (APP_DATA_DIR) e as permissões dela.", cause);
	}
}
