package com.santosediego.donorregistry.auth.resources;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import com.santosediego.donorregistry.auth.entities.UserAccount;
import com.santosediego.donorregistry.auth.services.ControlledPasswordEncoder;
import com.santosediego.donorregistry.auth.services.PasswordHasher;
import com.santosediego.donorregistry.auth.services.RecoveryCodeGenerator;
import com.santosediego.donorregistry.auth.services.exceptions.PasswordHashBusyException;
import com.santosediego.donorregistry.resources.exceptions.ResourceExceptionHandler;
import com.santosediego.donorregistry.support.LoginApiTestSupport;
import com.santosediego.donorregistry.support.TestPasswords;

import tools.jackson.databind.json.JsonMapper;

/** The routes that hash a password, with every slot taken. */
@Import(PasswordHashBusyApiTest.BusyConfig.class)
@ExtendWith(OutputCaptureExtension.class)
class PasswordHashBusyApiTest extends LoginApiTestSupport {

	private static final ControlledPasswordEncoder ENCODER = ControlledPasswordEncoder.argon2();
	private static final String MESSAGE = "O servidor está ocupado verificando senhas. Tente de novo em alguns segundos.";

	@Autowired
	private PasswordHasher hasher;
	@Autowired
	private RecoveryCodeGenerator generator;
	@Autowired
	private JsonMapper json;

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

	@ParameterizedTest(name = "usuário {0}")
	@ValueSource(strings = { USERNAME, "nao.existe" })
	@DisplayName("Dado as vagas ocupadas, quando faz login (usuário existente ou não), então recebe 503 no formato StandardError, com Retry-After e sem dado sensível")
	void loginAnswersServiceUnavailable(String username, CapturedOutput output) throws Exception {
		// Arrange
		ENCODER.occupy(hasher, 2);

		// Act
		ResultActions result = login(address, username, password);

		// Assert
		expectBusy(result, "/auth/login");
		assertThat(result.andReturn().getResponse().getContentAsString()).doesNotContain(username, password);
		assertThat(output.getAll()).doesNotContain(password);
	}

	@ParameterizedTest(name = "espera de {0} ms: Retry-After {1}")
	@CsvSource({ "1, 1", "2500, 3", "3000, 3" })
	@DisplayName("Dado a espera configurada, quando recusa, então o Retry-After são os segundos dela, arredondados para cima e no mínimo 1")
	void retryAfterComesFromTheConfiguredWait(long millis, String seconds) {
		// Act
		var response = new ResourceExceptionHandler().passwordHashBusy(
				new PasswordHashBusyException(Duration.ofMillis(millis)), new MockHttpServletRequest());

		// Assert
		assertThat(response.getHeaders().getFirst(HttpHeaders.RETRY_AFTER)).isEqualTo(seconds);
	}

	@Test
	@DisplayName("Dado 6 recusas por ocupado do mesmo endereço, quando as vagas voltam, então ele não está bloqueado e o login certo funciona")
	void busyIsNotAFailedLogin() throws Exception {
		// Arrange
		ENCODER.occupy(hasher, 2);
		for (int i = 0; i < 6; i++) {
			assertThat(loginStatus(address, USERNAME, password)).isEqualTo(503);
		}
		ENCODER.release();

		// Act
		int status = loginStatus(address, USERNAME, password);

		// Assert
		assertThat(status).isEqualTo(204);
	}

	@Test
	@DisplayName("Dado as vagas ocupadas, quando troca a senha 6 vezes, então recebe 503, nada muda e a conta não é bloqueada")
	void passwordChangeAnswersServiceUnavailable() throws Exception {
		// Arrange
		MockHttpSession session = loggedInSession();
		String newPassword = TestPasswords.next();
		String body = json.writeValueAsString(Map.of("currentPassword", password, "newPassword", newPassword));
		String hashBefore = storedPasswordHash();
		ENCODER.occupy(hasher, 2);
		for (int i = 0; i < 5; i++) {
			changePassword(session, body);
		}

		// Act
		ResultActions result = changePassword(session, body);

		// Assert
		expectBusy(result, "/auth/password");
		assertThat(storedPasswordHash()).isEqualTo(hashBefore);
		ENCODER.release();
		changePassword(session, body).andExpect(status().isNoContent());
	}

	@Test
	@DisplayName("Dado as vagas ocupadas, quando recupera a senha 6 vezes, então recebe 503, o código continua valendo e o endereço não é bloqueado")
	void recoveryAnswersServiceUnavailable() throws Exception {
		// Arrange
		String code = generator.next().formatted();
		UserAccount account = accounts.findById(adminId).orElseThrow();
		account.setRecoveryCodeHash(hasher.hash(code.replace("-", "")));
		accounts.saveAndFlush(account);
		String body = json.writeValueAsString(Map.of("recoveryCode", code, "newPassword", TestPasswords.next()));
		String hashBefore = storedPasswordHash();
		ENCODER.occupy(hasher, 2);
		for (int i = 0; i < 5; i++) {
			recover(body);
		}

		// Act
		ResultActions result = recover(body);

		// Assert
		expectBusy(result, "/auth/recovery");
		assertThat(storedPasswordHash()).isEqualTo(hashBefore);
		ENCODER.release();
		recover(body).andExpect(status().isOk());
	}

	private String storedPasswordHash() {
		return accounts.findById(adminId).orElseThrow().getPasswordHash();
	}

	private ResultActions changePassword(MockHttpSession session, String body) throws Exception {
		return mockMvc.perform(from(MockMvcRequestBuilders.post("/auth/password").session(session)
				.with(SecurityMockMvcRequestPostProcessors.csrf().asHeader())
				.contentType(MediaType.APPLICATION_JSON).content(body), address));
	}

	private ResultActions recover(String body) throws Exception {
		return mockMvc.perform(from(MockMvcRequestBuilders.post("/auth/recovery")
				.contentType(MediaType.APPLICATION_JSON).content(body), address));
	}

	private static void expectBusy(ResultActions result, String path) throws Exception {
		result.andExpect(status().isServiceUnavailable())
				.andExpect(header().string(HttpHeaders.RETRY_AFTER, "1"))
				.andExpect(jsonPath("$.status").value(503))
				.andExpect(jsonPath("$.error").value("Servidor ocupado"))
				.andExpect(jsonPath("$.message").value(MESSAGE))
				.andExpect(jsonPath("$.path").value(path));
	}
}
