package com.santosediego.donorregistry.auth.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;

import com.santosediego.donorregistry.auth.services.SetupCodeCheck;
import com.santosediego.donorregistry.auth.services.SetupCodeFile;
import com.santosediego.donorregistry.auth.services.SetupCodeVerifier;
import com.santosediego.donorregistry.support.TestSetupCodes;

/** The context every other Spring test uses (settings in src/test/resources/config). */
@SpringBootTest
@ActiveProfiles("test")
class SetupCodeInTestContextTest {

	private final ApplicationContext context;

	@Autowired
	SetupCodeInTestContextTest(ApplicationContext context) {
		this.context = context;
	}

	@Test
	@DisplayName("Dado o contexto padrão dos testes, quando sobe, então a inicialização do código fica desligada, a pasta é de teste e nada é aceito")
	void startupIsOffAndNothingIsAccepted() {
		// Arrange
		SetupCodeVerifier verifier = context.getBean(SetupCodeVerifier.class); // fails if there is more than one

		// Act
		SetupCodeCheck result = verifier.check(TestSetupCodes.next());

		// Assert
		assertThat(context.getBeansOfType(SetupCodeStartupRunner.class)).isEmpty();
		assertThat(result).isEqualTo(new SetupCodeCheck.Unavailable());
		assertThat(context.getBean(SetupCodeFile.class).path())
				.isEqualTo(Path.of("target", "test-data", "setup-code.txt"))
				.doesNotExist();
	}
}
