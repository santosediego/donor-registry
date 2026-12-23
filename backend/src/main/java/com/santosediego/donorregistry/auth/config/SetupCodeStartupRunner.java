package com.santosediego.donorregistry.auth.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;

import com.santosediego.donorregistry.auth.repositories.UserAccountRepository;
import com.santosediego.donorregistry.auth.services.ConfiguredSetupCode;
import com.santosediego.donorregistry.auth.services.SetupCode;
import com.santosediego.donorregistry.auth.services.SetupCodeFile;
import com.santosediego.donorregistry.auth.services.SetupCodeGenerator;
import com.santosediego.donorregistry.auth.services.SetupCodeVerifier;
import com.santosediego.donorregistry.auth.services.exceptions.SetupCodeStorageException;

/**
 * Runs once the application is up (database migrated). Without an administrator, loads the setup
 * code and shows the box in the log. With one, only removes a file that was left behind.
 * The box is the only place where a code is ever logged.
 */
public class SetupCodeStartupRunner implements ApplicationRunner {

	private static final Logger LOG = LoggerFactory.getLogger(SetupCodeStartupRunner.class);

	private static final String BOX = """

			============================================
			 Registro de Doadores · configuração inicial
			 Código de configuração: {}
			 Abra o endereço do sistema e informe o código.
			============================================""";

	private static final String CONFIGURED_CODE_NOTICE = "o definido em SETUP_CODE (não é mostrado)";

	private final UserAccountRepository accounts;
	private final ConfiguredSetupCode configured;
	private final SetupCodeFile file;
	private final SetupCodeGenerator generator;
	private final SetupCodeVerifier verifier;

	public SetupCodeStartupRunner(UserAccountRepository accounts, ConfiguredSetupCode configured, SetupCodeFile file,
			SetupCodeGenerator generator, SetupCodeVerifier verifier) {
		this.accounts = accounts;
		this.configured = configured;
		this.file = file;
		this.generator = generator;
		this.verifier = verifier;
	}

	@Override
	public void run(ApplicationArguments args) {
		// If the database cannot answer, the exception stops the startup: never assume there is no administrator
		if (accounts.count() > 0) {
			removeLeftoverFile();
			return;
		}
		configured.code().ifPresentOrElse(this::useConfiguredCode, this::useStoredOrNewCode);
	}

	private void useConfiguredCode(SetupCode code) {
		file.delete(); // a generated code from an earlier start has no use anymore
		verifier.use(code);
		LOG.warn(BOX, CONFIGURED_CODE_NOTICE);
	}

	// Reusing the stored code: a restart in the middle of the setup does not void the copied code
	private void useStoredOrNewCode() {
		SetupCode code = file.read().map(this::reuse).orElseGet(this::generateAndStore);
		verifier.use(code);
		LOG.warn(BOX, code.formatted());
	}

	private SetupCode reuse(SetupCode stored) {
		file.restrictToOwner();
		return stored;
	}

	private SetupCode generateAndStore() {
		SetupCode code = generator.next();
		file.write(code);
		return code;
	}

	// The system is already set up: a file that cannot be deleted must not take it down
	private void removeLeftoverFile() {
		try {
			file.delete();
		} catch (SetupCodeStorageException e) {
			LOG.warn("Could not delete the leftover setup code file; delete it by hand: {}",
					file.path().toAbsolutePath(), e);
		}
	}
}
