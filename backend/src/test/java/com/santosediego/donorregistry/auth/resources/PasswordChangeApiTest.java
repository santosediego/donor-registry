package com.santosediego.donorregistry.auth.resources;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.text.Normalizer;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import com.santosediego.donorregistry.auth.entities.UserAccount;
import com.santosediego.donorregistry.support.LoginApiTestSupport;
import com.santosediego.donorregistry.support.TestPasswords;

import jakarta.servlet.http.Cookie;
import tools.jackson.databind.json.JsonMapper;

/**
 * POST /auth/password with real logins (H2, profile test). The 401 without login and the 403 without
 * a token for a request without login are already proved for every route by RouteInventoryTest.
 * The CSRF token is typed by hand, as in CsrfApiTest: csrf() of Spring Security Test would replace
 * the token repository of the context these classes share, and CsrfApiTest would then fail.
 */
@ExtendWith(OutputCaptureExtension.class)
class PasswordChangeApiTest extends LoginApiTestSupport {

	private static final String PROTECTED_ROUTE = "/donors?size=1";
	private static final String TOKEN = "token-de-teste";

	@Autowired
	private JsonMapper jsonMapper;

	private String body(String currentPassword, String newPassword) {
		Map<String, Object> body = new HashMap<>();
		body.put("currentPassword", currentPassword);
		body.put("newPassword", newPassword);
		return jsonMapper.writeValueAsString(body);
	}

	private MockHttpServletRequestBuilder changeRequest(MockHttpSession session, String currentPassword,
			String newPassword) {
		return from(MockMvcRequestBuilders.post("/auth/password").session(session)
				.contentType(MediaType.APPLICATION_JSON).content(body(currentPassword, newPassword)), address);
	}

	private ResultActions change(MockHttpSession session, String currentPassword, String newPassword)
			throws Exception {
		return mockMvc.perform(changeRequest(session, currentPassword, newPassword)
				.cookie(new Cookie("XSRF-TOKEN", TOKEN)).header("X-XSRF-TOKEN", TOKEN));
	}

	private String storedHash() {
		return accounts.findById(adminId).orElseThrow().getPasswordHash();
	}

	@Test
	@DisplayName("A-1: Dado um administrador logado, quando troca a senha sem o token de CSRF, então responde 403 e a senha não muda")
	void withoutTheCsrfTokenAnswersForbidden() throws Exception {
		// Arrange
		MockHttpSession session = loggedInSession();
		String hashBefore = storedHash();

		// Act
		var result = mockMvc.perform(changeRequest(session, password, TestPasswords.next()));

		// Assert
		result.andExpect(status().isForbidden());
		assertThat(storedHash()).isEqualTo(hashBefore);
	}

	@Test
	@DisplayName("A-2: Dado a senha atual certa e uma nova válida, quando troca, então responde 204 e só a nova entra")
	void changesThePassword() throws Exception {
		// Arrange
		MockHttpSession session = loggedInSession();
		String newPassword = TestPasswords.next();

		// Act
		MockHttpServletResponse response = change(session, password, newPassword).andReturn().getResponse();

		// Assert
		assertThat(response.getStatus()).isEqualTo(204);
		assertThat(response.getContentAsString()).isEmpty();
		assertThat(loginStatus(address, USERNAME, password)).isEqualTo(401);
		assertThat(loginStatus(address, USERNAME, newPassword)).isEqualTo(204);
	}

	@Test
	@DisplayName("A-3: Dado a senha atual errada, quando troca, então responde 400 no campo currentPassword e a senha não muda")
	void wrongCurrentPasswordChangesNothing() throws Exception {
		// Arrange
		MockHttpSession session = loggedInSession();
		String hashBefore = storedHash();

		// Act
		var result = change(session, "senha atual errada " + UUID.randomUUID(), TestPasswords.next());

		// Assert
		result.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.length()").value(1))
				.andExpect(jsonPath("$.errors[0].fieldName").value("currentPassword"))
				.andExpect(jsonPath("$.errors[0].message").value("Senha atual incorreta."));
		assertThat(storedHash()).isEqualTo(hashBefore);
		assertThat(loginStatus(address, USERNAME, password)).isEqualTo(204);
	}

	static Stream<Arguments> newPasswordsOutOfThePolicy() {
		return Stream.of(
				Arguments.of("curta demais", "A senha deve ter pelo menos 15 caracteres."),
				Arguments.of("", "A senha é obrigatória."),
				Arguments.of(null, "A senha é obrigatória."));
	}

	@ParameterizedTest(name = "[{index}] nova senha = \"{0}\"")
	@MethodSource("newPasswordsOutOfThePolicy")
	@DisplayName("A-4: Dado uma senha nova fora da política, quando troca, então responde 400 no campo newPassword e a senha não muda")
	void newPasswordOutOfThePolicyChangesNothing(String newPassword, String expectedMessage) throws Exception {
		// Arrange
		MockHttpSession session = loggedInSession();
		String hashBefore = storedHash();

		// Act
		var result = change(session, password, newPassword);

		// Assert
		result.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.length()").value(1))
				.andExpect(jsonPath("$.errors[0].fieldName").value("newPassword"))
				.andExpect(jsonPath("$.errors[0].message").value(expectedMessage));
		assertThat(storedHash()).isEqualTo(hashBefore);
	}

	@Test
	@DisplayName("A-4: Dado uma senha nova igual à atual, escrita em outra forma Unicode, quando troca, então responde 400 e a senha não muda")
	void newPasswordEqualToTheCurrentChangesNothing() throws Exception {
		// Arrange
		String composed = Normalizer.normalize("senha de teste café " + UUID.randomUUID(), Normalizer.Form.NFC);
		String decomposed = Normalizer.normalize(composed, Normalizer.Form.NFD);
		adminId = saveAdministrator(composed);
		MockHttpSession session = (MockHttpSession) login(address, USERNAME, composed).andReturn().getRequest()
				.getSession(false);
		String hashBefore = storedHash();

		// Act
		var result = change(session, composed, decomposed);

		// Assert
		assertThat(decomposed).isNotEqualTo(composed);
		result.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.length()").value(1))
				.andExpect(jsonPath("$.errors[0].fieldName").value("newPassword"))
				.andExpect(jsonPath("$.errors[0].message").value("A nova senha deve ser diferente da atual."));
		assertThat(storedHash()).isEqualTo(hashBefore);
	}

	@Test
	@DisplayName("A-5: Dado outra sessão aberta antes da troca, quando a senha muda, então ela recebe 401 numa rota protegida")
	void theOtherSessionsEnd() throws Exception {
		// Arrange
		MockHttpSession other = loggedInSession();
		MockHttpSession changer = loggedInSession();
		get(PROTECTED_ROUTE, other).andExpect(status().isOk());

		// Act
		change(changer, password, TestPasswords.next()).andExpect(status().isNoContent());
		var result = get(PROTECTED_ROUTE, other);

		// Assert
		result.andExpect(status().isUnauthorized());
		assertThat(other.isInvalid()).isTrue();
	}

	@Test
	@DisplayName("A-6: Dado a sessão que trocou a senha, quando faz o pedido seguinte, então continua logada com outro id")
	void theChangingSessionGoesOnWithANewId() throws Exception {
		// Arrange
		MockHttpSession session = loggedInSession();
		String idBefore = session.getId();

		// Act
		change(session, password, TestPasswords.next()).andExpect(status().isNoContent());
		var result = get(PROTECTED_ROUTE, session);

		// Assert
		result.andExpect(status().isOk());
		assertThat(session.getId()).isNotEqualTo(idBefore);
	}

	@Test
	@DisplayName("A-5: Dado uma sessão aberta, quando o hash muda direto no banco (como faria outro processo), então ela recebe 401")
	void aChangeMadeOutsideTheServerAlsoEndsTheSessions() throws Exception {
		// Arrange
		MockHttpSession session = loggedInSession();
		get(PROTECTED_ROUTE, session).andExpect(status().isOk());
		UserAccount account = accounts.findById(adminId).orElseThrow();
		account.setPasswordHash(factory.newAccount(USERNAME, TestPasswords.next()).getPasswordHash());

		// Act
		accounts.saveAndFlush(account);
		var result = get(PROTECTED_ROUTE, session);

		// Assert
		result.andExpect(status().isUnauthorized());
	}

	@Test
	@DisplayName("A-7: Dado 5 senhas atuais erradas, quando tenta de novo com a certa, então recebe 429 com Retry-After e o login segue funcionando")
	void fiveWrongCurrentPasswordsBlockEvenTheRightOne() throws Exception {
		// Arrange
		MockHttpSession session = loggedInSession();
		String hashBefore = storedHash();
		for (int i = 1; i < 5; i++) {
			change(session, "senha atual errada " + i + UUID.randomUUID(), TestPasswords.next())
					.andExpect(status().isBadRequest());
		}

		// Act
		var fifth = change(session, "senha atual errada 5" + UUID.randomUUID(), TestPasswords.next());
		var right = change(session, password, TestPasswords.next());

		// Assert
		fifth.andExpect(status().isTooManyRequests()).andExpect(header().string("Retry-After", "60"));
		right.andExpect(status().isTooManyRequests()).andExpect(header().exists("Retry-After"));
		assertThat(storedHash()).isEqualTo(hashBefore);
		// Another counter: the login of the same address is not blocked
		assertThat(loginStatus(address, USERNAME, password)).isEqualTo(204);
	}

	@Test
	@DisplayName("A-8: Dado senhas marcadas, quando a troca falha e dá certo, então nem as senhas nem o hash aparecem na resposta ou no log")
	void secretsNeverShowUp(CapturedOutput output) throws Exception {
		// Arrange
		MockHttpSession session = loggedInSession();
		String wrongCurrent = "segredo-atual-" + UUID.randomUUID();
		String rejectedNew = " segredo-novo-" + UUID.randomUUID(); // starts with a space: out of the policy
		String newPassword = TestPasswords.next();
		StringBuilder responses = new StringBuilder();

		// Act
		responses.append(change(session, wrongCurrent, newPassword).andReturn().getResponse().getContentAsString());
		responses.append(change(session, password, rejectedNew).andReturn().getResponse().getContentAsString());
		MockHttpServletResponse success = change(session, password, newPassword).andReturn().getResponse();
		responses.append(success.getContentAsString());
		String newHash = storedHash();

		// Assert
		assertThat(success.getStatus()).isEqualTo(204);
		assertThat(success.getContentAsString()).isEmpty();
		assertThat(responses).doesNotContain(wrongCurrent, rejectedNew.strip(), password, newPassword, newHash);
		assertThat(output).contains("Password changed (account id=" + adminId + ").")
				.doesNotContain(wrongCurrent, rejectedNew.strip(), password, newPassword, newHash, USERNAME);
	}
}
