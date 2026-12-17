package com.santosediego.donorregistry.auth.services;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

import com.santosediego.donorregistry.auth.repositories.UserAccountRepository;
import com.santosediego.donorregistry.support.FirstUseApiTestSupport;

import tools.jackson.databind.json.JsonMapper;

/** FirstUseService.finishSetup is public so that another way of creating the administrator ends the first use the same way. */
class FirstUseFinishSetupTest extends FirstUseApiTestSupport {

	@Autowired
	private FirstUseService service;

	@Autowired
	FirstUseFinishSetupTest(MockMvc mockMvc, SetupCodeVerifier verifier, UserAccountRepository accounts,
			SetupCodeFile codeFile, JsonMapper jsonMapper) {
		super(mockMvc, verifier, accounts, codeFile, jsonMapper);
	}

	@Test
	@DisplayName("Dado um código carregado e gravado em arquivo, quando encerra o primeiro uso, então o código some da memória e o arquivo é apagado")
	void forgetsTheCodeAndDeletesItsFile() {
		// Arrange
		codeFile.write(SetupCode.parse(code).orElseThrow());
		assertThat(codeFile.path()).exists();

		// Act
		service.finishSetup(1L);

		// Assert
		assertThat(verifier.check(code)).isInstanceOf(SetupCodeCheck.Unavailable.class);
		assertThat(codeFile.path()).doesNotExist();
	}
}
