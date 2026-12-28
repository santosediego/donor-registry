package com.santosediego.donorregistry.auth.resources;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.santosediego.donorregistry.auth.repositories.UserAccountRepository;
import com.santosediego.donorregistry.auth.services.ControlledPasswordEncoder;
import com.santosediego.donorregistry.auth.services.PasswordHasher;
import com.santosediego.donorregistry.auth.services.SetupCodeFile;
import com.santosediego.donorregistry.auth.services.SetupCodeVerifier;
import com.santosediego.donorregistry.support.FirstUseApiTestSupport;
import com.santosediego.donorregistry.support.TestPasswords;

import tools.jackson.databind.json.JsonMapper;

/** The first use with every password slot taken. */
@Import(SetupAdminBusyApiTest.BusyConfig.class)
class SetupAdminBusyApiTest extends FirstUseApiTestSupport {

	private static final ControlledPasswordEncoder ENCODER = ControlledPasswordEncoder.argon2();

	@Autowired
	private PasswordHasher hasher;

	@Autowired
	SetupAdminBusyApiTest(MockMvc mockMvc, SetupCodeVerifier verifier, UserAccountRepository accounts,
			SetupCodeFile codeFile, JsonMapper jsonMapper) {
		super(mockMvc, verifier, accounts, codeFile, jsonMapper);
	}

	@TestConfiguration(proxyBeanMethods = false)
	static class BusyConfig {

		@Bean
		@Primary
		PasswordHasher busyPasswordHasher() {
			return ENCODER.hasher(2, Duration.ofMillis(50));
		}
	}

	@AfterEach
	void freeTheSlots() throws Exception {
		ENCODER.release();
	}

	@Test
	@DisplayName("Dado as vagas ocupadas, quando cria o administrador, então recebe 503, nada é gravado e o código de configuração continua valendo")
	void creatingTheAdministratorAnswersServiceUnavailable() throws Exception {
		// Arrange
		String password = TestPasswords.next();
		ENCODER.occupy(hasher, 2);

		// Act
		ResultActions result = createAdmin(code, "admin.teste", password);

		// Assert
		result.andExpect(status().isServiceUnavailable()).andExpect(header().string(HttpHeaders.RETRY_AFTER, "1"));
		assertThat(accounts.count()).isZero();
		ENCODER.release();
		createAdmin(code, "admin.teste", password).andExpect(status().isCreated());
	}
}
