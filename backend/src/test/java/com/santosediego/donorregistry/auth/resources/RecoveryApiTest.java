package com.santosediego.donorregistry.auth.resources;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import com.jayway.jsonpath.JsonPath;
import com.santosediego.donorregistry.auth.entities.UserAccount;
import com.santosediego.donorregistry.auth.services.PasswordHasher;
import com.santosediego.donorregistry.auth.services.RecoveryCodeGenerator;
import com.santosediego.donorregistry.support.LoginApiTestSupport;
import com.santosediego.donorregistry.support.TestPasswords;

import tools.jackson.databind.json.JsonMapper;

/**
 * POST /auth/recovery with real requests (H2, profile test): the password reset with the recovery
 * code, without a login. No CSRF token is sent anywhere here: the route is outside CSRF on purpose.
 */
@ExtendWith(OutputCaptureExtension.class)
class RecoveryApiTest extends LoginApiTestSupport {

	private static final String PROTECTED_ROUTE = "/donors?size=1";
	private static final String FORMAT = "[0-9A-HJKMNP-TV-Z]{4}(-[0-9A-HJKMNP-TV-Z]{4}){3}";
	private static final String ABSENT = "<ausente>";

	@Autowired
	private JsonMapper jsonMapper;
	@Autowired
	private PasswordHasher hasher;
	@Autowired
	private RecoveryCodeGenerator generator;

	/** Gives the administrator of this test a recovery code, as the first use does, and returns it. */
	private String giveTheAdministratorACode() {
		String code = generator.next().formatted();
		UserAccount account = accounts.findById(adminId).orElseThrow();
		account.setRecoveryCodeHash(hasher.hash(code.replace("-", "")));
		accounts.saveAndFlush(account);
		return code;
	}

	private UserAccount stored() {
		return accounts.findById(adminId).orElseThrow();
	}

	private ResultActions recover(String remoteAddress, String code, String newPassword) throws Exception {
		Map<String, Object> body = new HashMap<>();
		if (!ABSENT.equals(code)) {
			body.put("recoveryCode", code);
		}
		body.put("newPassword", newPassword);
		return mockMvc.perform(from(MockMvcRequestBuilders.post("/auth/recovery")
				.contentType(MediaType.APPLICATION_JSON).content(jsonMapper.writeValueAsString(body)), remoteAddress));
	}

	private static void expectTheRefusal(ResultActions result) throws Exception {
		result.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.error").value("Código incorreto"))
				.andExpect(jsonPath("$.message").value("Código de recuperação inválido."))
				.andExpect(jsonPath("$.path").value("/auth/recovery"));
	}

	@Test
	@DisplayName("R-1: Dado o código certo digitado em minúsculas e com espaços, sem sessão nem token, quando redefine, então troca a senha, devolve um código novo, e o usado deixa de valer")
	void resetsThePasswordAndReplacesTheCode() throws Exception {
		// Arrange
		String code = giveTheAdministratorACode();
		String typed = code.toLowerCase().replace("-", " ");
		String newPassword = TestPasswords.next();

		// Act
		ResultActions result = recover(address, typed, newPassword);

		// Assert
		result.andExpect(status().isOk()).andExpect(header().string("Cache-Control", containsString("no-store")));
		MockHttpServletResponse response = result.andReturn().getResponse();
		assertThat(result.andReturn().getRequest().getSession(false)).as("the reset does not log in").isNull();
		String newCode = JsonPath.read(response.getContentAsString(), "$.recoveryCode");
		assertThat(newCode).matches(FORMAT).isNotEqualTo(code);
		assertThat(loginStatus(newAddress(), USERNAME, password)).as("old password").isEqualTo(401);
		assertThat(loginStatus(newAddress(), USERNAME, newPassword)).as("new password").isEqualTo(204);
		expectTheRefusal(recover(newAddress(), code, TestPasswords.next()));
		recover(newAddress(), newCode, TestPasswords.next()).andExpect(status().isOk());
	}

	@ParameterizedTest(name = "[{index}] {0}")
	@CsvSource(delimiter = '|', value = { "errado|ERRADO", "mal formado|K7QM-0XD2", "com U|K7QM-0XD2-1TWP-HNUR",
			"com acento|K7QM-0XD2-1TWP-HNÁR", "vazio|''", "nulo|", "ausente|" + ABSENT })
	@DisplayName("R-2: Dado um código recusado (errado, mal formado, vazio, nulo ou ausente), quando redefine, então a mesma resposta 403 e nada muda")
	void everyRejectedCodeGetsTheSameAnswer(String caso, String typed) throws Exception {
		// Arrange
		String code = giveTheAdministratorACode();
		String attempt = "ERRADO".equals(typed) ? generator.next().formatted() : typed;
		UserAccount before = stored();

		// Act
		ResultActions result = recover(address, attempt, TestPasswords.next());

		// Assert
		expectTheRefusal(result);
		assertThat(stored().getPasswordHash()).isEqualTo(before.getPasswordHash());
		assertThat(stored().getRecoveryCodeHash()).isEqualTo(before.getRecoveryCodeHash());
		assertThat(hasher.matches(code.replace("-", ""), stored().getRecoveryCodeHash())).isTrue();
	}

	@Test
	@DisplayName("R-2: Dado o sistema sem administrador, quando alguém tenta redefinir, então a mesma resposta 403 e nada é criado")
	void withoutAnAdministratorTheAnswerIsTheSame() throws Exception {
		// Arrange
		accounts.deleteAll();

		// Act
		ResultActions result = recover(address, generator.next().formatted(), TestPasswords.next());

		// Assert
		expectTheRefusal(result);
		assertThat(accounts.count()).isZero();
	}

	@Test
	@DisplayName("R-2: Dado um administrador criado antes do código de recuperação (sem código no banco), quando tenta redefinir, então a mesma resposta 403")
	void anAdministratorWithoutACodeGetsTheSameAnswer() throws Exception {
		// Arrange
		String hashBefore = stored().getPasswordHash();
		assertThat(stored().getRecoveryCodeHash()).isNull();

		// Act
		ResultActions result = recover(address, generator.next().formatted(), TestPasswords.next());

		// Assert
		expectTheRefusal(result);
		assertThat(stored().getPasswordHash()).isEqualTo(hashBefore);
		assertThat(stored().getRecoveryCodeHash()).isNull();
	}

	@Test
	@DisplayName("R-3: Dado o código certo e uma senha nova fora da política, quando redefine, então 400 no campo newPassword e o código não é consumido")
	void aRejectedNewPasswordDoesNotUseTheCodeUp() throws Exception {
		// Arrange
		String code = giveTheAdministratorACode();
		UserAccount before = stored();

		// Act
		ResultActions result = recover(address, code, "curta");

		// Assert
		result.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[0].fieldName").value("newPassword"))
				.andExpect(jsonPath("$.errors[0].message").value("A senha deve ter pelo menos 15 caracteres."));
		assertThat(stored().getPasswordHash()).isEqualTo(before.getPasswordHash());
		assertThat(stored().getRecoveryCodeHash()).isEqualTo(before.getRecoveryCodeHash());
		recover(address, code, TestPasswords.next()).andExpect(status().isOk());
	}

	@Test
	@DisplayName("R-4: Dado 5 códigos errados de um endereço, quando tenta de novo com o certo, então recebe 429 com Retry-After, nada muda e o login do endereço segue funcionando")
	void fiveWrongCodesBlockEvenTheRightOne() throws Exception {
		// Arrange
		String code = giveTheAdministratorACode();
		UserAccount before = stored();
		for (int i = 1; i < 5; i++) {
			expectTheRefusal(recover(address, generator.next().formatted(), TestPasswords.next()));
		}

		// Act
		ResultActions fifth = recover(address, generator.next().formatted(), TestPasswords.next());
		ResultActions right = recover(address, code, TestPasswords.next());

		// Assert
		fifth.andExpect(status().isTooManyRequests()).andExpect(header().string("Retry-After", "60"));
		right.andExpect(status().isTooManyRequests()).andExpect(header().exists("Retry-After"));
		assertThat(stored().getPasswordHash()).isEqualTo(before.getPasswordHash());
		assertThat(stored().getRecoveryCodeHash()).isEqualTo(before.getRecoveryCodeHash());
		// Another counter: the login of the same address is not blocked
		assertThat(loginStatus(address, USERNAME, password)).isEqualTo(204);
	}

	@Test
	@DisplayName("R-4: Dado um endereço com o login bloqueado, quando redefine com o código certo, então funciona: os contadores não se misturam")
	void aBlockedLoginDoesNotBlockTheRecovery() throws Exception {
		// Arrange
		String code = giveTheAdministratorACode();
		for (int i = 1; i <= 5; i++) {
			loginStatus(address, USERNAME, "senha errada " + i + UUID.randomUUID());
		}
		assertThat(loginStatus(address, USERNAME, password)).as("login blocked").isEqualTo(429);

		// Act
		ResultActions result = recover(address, code, TestPasswords.next());

		// Assert
		result.andExpect(status().isOk());
	}

	@Test
	@DisplayName("R-6: Dado uma sessão aberta antes, quando a senha é redefinida pelo código, então ela recebe 401 numa rota protegida")
	void theOpenSessionsEnd() throws Exception {
		// Arrange
		MockHttpSession session = loggedInSession();
		get(PROTECTED_ROUTE, session).andExpect(status().isOk());
		String code = giveTheAdministratorACode();

		// Act
		recover(newAddress(), code, TestPasswords.next()).andExpect(status().isOk());
		ResultActions result = get(PROTECTED_ROUTE, session);

		// Assert
		result.andExpect(status().isUnauthorized());
		assertThat(session.isInvalid()).isTrue();
	}

	@Test
	@DisplayName("K-3: Dado códigos e senhas marcados, quando a redefinição falha e dá certo, então nenhum código, senha ou hash aparece na resposta de erro ou no log")
	void secretsNeverShowUp(CapturedOutput output) throws Exception {
		// Arrange
		String code = giveTheAdministratorACode();
		String oldCodeHash = stored().getRecoveryCodeHash();
		String wrongCode = generator.next().formatted();
		String rejectedPassword = " segredo-novo-" + UUID.randomUUID(); // starts with a space: out of the policy
		String newPassword = TestPasswords.next();
		StringBuilder errors = new StringBuilder();

		// Act
		errors.append(recover(address, wrongCode, newPassword).andReturn().getResponse().getContentAsString());
		errors.append(recover(address, code, rejectedPassword).andReturn().getResponse().getContentAsString());
		String body = recover(address, code, newPassword).andReturn().getResponse().getContentAsString();
		String newCode = JsonPath.read(body, "$.recoveryCode");
		UserAccount after = stored();

		// Assert
		String[] secrets = { code, code.replace("-", ""), wrongCode, wrongCode.replace("-", ""), newCode,
				newCode.replace("-", ""), rejectedPassword.strip(), newPassword, password, oldCodeHash,
				after.getRecoveryCodeHash(), after.getPasswordHash() };
		assertThat(errors).doesNotContain(secrets);
		assertThat(body).doesNotContain(after.getRecoveryCodeHash(), after.getPasswordHash(), newPassword);
		assertThat(output).contains("Password reset with the recovery code (account id=" + adminId + ").")
				.doesNotContain(secrets).doesNotContain(USERNAME);
	}
}
