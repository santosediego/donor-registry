package com.santosediego.donorregistry.auth.resources;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.text.Normalizer;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import com.santosediego.donorregistry.support.LoginApiTestSupport;

@ExtendWith(OutputCaptureExtension.class)
class LoginApiTest extends LoginApiTestSupport {

	@Test
	@DisplayName("Dado usuário e senha certos, quando faz login, então responde 204 sem corpo")
	void rightCredentialsAnswerWithoutBody() throws Exception {
		// Arrange
		String body = loginBody(USERNAME, password);

		// Act
		MockHttpServletResponse response = postLogin(address, body, null).andReturn().getResponse();

		// Assert
		assertThat(response.getStatus()).isEqualTo(204);
		assertThat(response.getContentAsString()).isEmpty();
	}

	@Test
	@DisplayName("Dado um login certo, quando olha a sessão, então o contexto de segurança guarda só o id da conta")
	void sessionHoldsTheAccountId() throws Exception {
		// Arrange
		String body = loginBody(USERNAME, password);

		// Act
		MockHttpSession session = (MockHttpSession) postLogin(address, body, null).andReturn().getRequest()
				.getSession(false);

		// Assert
		SecurityContext context = (SecurityContext) session
				.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
		assertThat(context.getAuthentication().isAuthenticated()).isTrue();
		assertThat(context.getAuthentication().getPrincipal()).isEqualTo(adminId);
		assertThat(context.getAuthentication().getCredentials()).isNull();
	}

	@ParameterizedTest
	@ValueSource(strings = { "ADMIN.TESTE", "Admin.Teste", "  admin.teste  " })
	@DisplayName("Dado o usuário com maiúsculas ou espaços nas pontas, quando faz login, então entra")
	void usernameIsNormalized(String typed) throws Exception {
		// Arrange
		String body = loginBody(typed, password);

		// Act
		var result = postLogin(address, body, null);

		// Assert
		result.andExpect(status().isNoContent());
	}

	@Test
	@DisplayName("Dado senha errada e usuário inexistente, quando faz login, então as respostas são idênticas")
	void wrongPasswordAndUnknownUserLookTheSame() throws Exception {
		// Arrange
		String wrongPassword = loginBody(USERNAME, password + "x");
		String unknownUser = loginBody("outra.pessoa", password);

		// Act
		MockHttpServletResponse first = postLogin(address, wrongPassword, null).andReturn().getResponse();
		MockHttpServletResponse second = postLogin(newAddress(), unknownUser, null).andReturn().getResponse();

		// Assert
		assertThat(first.getStatus()).isEqualTo(401);
		assertThat(second.getStatus()).isEqualTo(401);
		assertThat(withoutTimestamp(second)).isEqualTo(withoutTimestamp(first))
				.contains("Usuário ou senha incorretos.");
	}

	@Test
	@DisplayName("Dado que ainda não há administrador, quando faz login, então responde como usuário ou senha incorretos")
	void withoutAdministratorTheAnswerIsTheSame() throws Exception {
		// Arrange
		accounts.deleteAll();

		// Act
		var result = login(address, USERNAME, password);

		// Assert
		result.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.message").value("Usuário ou senha incorretos."));
	}

	static String[] rejectedBodies() {
		String huge = "a".repeat(100_000);
		return new String[] { "{}", "{\"username\":null,\"password\":null}", "{\"username\":\"\",\"password\":\"\"}",
				"{\"username\":\"admin.teste\"}", "{\"username\":\"" + huge + "\",\"password\":\"" + huge + "\"}",
				"{\"username\":\"admin😀\",\"password\":\"😀😀\"}",
				"{\"username\":\"admin\\u0000\",\"password\":\"abc\\u0000\\u0007\"}",
				"{\"username\":123,\"password\":456}" };
	}

	@ParameterizedTest
	@MethodSource("rejectedBodies")
	@DisplayName("Dado um JSON válido com valores impossíveis, quando faz login, então responde 401 e nunca 500")
	void impossibleValuesAreRejected(String body) throws Exception {
		// Arrange
		String from = newAddress();

		// Act
		var result = postLogin(from, body, null);

		// Assert
		if (body.length() > 64 * 1024) {
			// Part 12: the contract changed on purpose. A body above 64 KiB gets a 413 before it reaches the
			// login, and is not a failed attempt: four wrong passwords later the address is still not blocked
			result.andExpect(status().isContentTooLarge());
			for (int i = 0; i < 4; i++) {
				assertThat(loginStatus(from, USERNAME, password + "x")).isEqualTo(401);
			}
		} else if (body.contains("\\u0000")) {
			// Part 12: the contract changed on purpose. The null character is refused in a central place (400)
			// and is not a failed attempt: four wrong passwords later the address is still not blocked
			// (the fifth failure would be a 429)
			result.andExpect(status().isBadRequest());
			for (int i = 0; i < 4; i++) {
				assertThat(loginStatus(from, USERNAME, password + "x")).isEqualTo(401);
			}
		} else {
			result.andExpect(status().isUnauthorized());
		}
	}

	@ParameterizedTest
	@ValueSource(strings = { "", "null", "[]", "{", "{\"username\":{}}" })
	@DisplayName("Dado um corpo ausente ou ilegível, quando faz login, então responde 400 no formato padrão")
	void unreadableBodyIsABadRequest(String body) throws Exception {
		// Arrange
		String from = newAddress();

		// Act
		var result = postLogin(from, body, null);

		// Assert
		result.andExpect(status().isBadRequest()).andExpect(jsonPath("$.path").value("/auth/login"));
	}

	@Test
	@DisplayName("Dado outro tipo de conteúdo ou outro método, quando chama o login, então responde 415 e 405")
	void otherContentTypeAndMethodAreRefused() throws Exception {
		// Arrange
		var form = MockMvcRequestBuilders.post("/auth/login").contentType(MediaType.APPLICATION_FORM_URLENCODED)
				.content("username=a");
		var get = MockMvcRequestBuilders.get("/auth/login");

		// Act
		var formResult = mockMvc.perform(form);
		var getResult = mockMvc.perform(get);

		// Assert
		formResult.andExpect(status().isUnsupportedMediaType());
		getResult.andExpect(status().isMethodNotAllowed());
	}

	@Test
	@DisplayName("Dado usuário e senha marcados, quando o login falha, dá certo ou o JSON é malformado, então não aparecem na resposta nem no log")
	void typedValuesNeverShowUp(CapturedOutput output) throws Exception {
		// Arrange
		String typedUser = "marca-" + UUID.randomUUID().toString().substring(0, 8);
		String typedPassword = "segredo-" + UUID.randomUUID();
		String malformed = "{\"username\":\"" + typedUser + "\",\"password\":\"" + typedPassword + "\"";
		StringBuilder responses = new StringBuilder();

		// Act
		responses.append(login(address, typedUser, typedPassword).andReturn().getResponse().getContentAsString());
		responses.append(login(address, USERNAME, typedPassword).andReturn().getResponse().getContentAsString());
		responses.append(postLogin(address, malformed, null).andReturn().getResponse().getContentAsString());
		login(address, USERNAME, password).andExpect(status().isNoContent());

		// Assert
		assertThat(responses).doesNotContain(typedUser, typedPassword, USERNAME);
		assertThat(output).contains("Login succeeded.")
				.doesNotContain(typedUser, typedPassword, password, USERNAME);
	}

	@Test
	@DisplayName("Dado uma sessão que já existia, quando faz login, então ela é invalidada e nasce outra")
	void loginReplacesTheSession() throws Exception {
		// Arrange
		MockHttpSession before = new MockHttpSession();
		String body = loginBody(USERNAME, password);

		// Act
		var after = (MockHttpSession) postLogin(address, body, before).andReturn().getRequest().getSession(false);

		// Assert
		assertThat(before.isInvalid()).isTrue();
		assertThat(after.getId()).isNotEqualTo(before.getId());
	}

	@Test
	@DisplayName("Dado um login que falha, quando termina, então nenhuma sessão é criada")
	void failedLoginCreatesNoSession() throws Exception {
		// Arrange
		String body = loginBody(USERNAME, password + "x");

		// Act
		var result = postLogin(address, body, null).andReturn();

		// Assert
		assertThat(result.getRequest().getSession(false)).isNull();
	}

	@Test
	@DisplayName("Dado uma senha cadastrada com acento composto, quando digitada com acento decomposto, então entra")
	void decomposedAccentsMatch() throws Exception {
		// Arrange
		String composed = Normalizer.normalize("coração é uma palavra " + UUID.randomUUID(), Normalizer.Form.NFC);
		saveAdministrator(composed);
		String decomposed = Normalizer.normalize(composed, Normalizer.Form.NFD);

		// Act
		var result = login(address, USERNAME, decomposed);

		// Assert
		assertThat(decomposed).isNotEqualTo(composed);
		result.andExpect(status().isNoContent());
	}

	@Test
	@DisplayName("Dado uma senha com &, +, % e espaço no meio, quando faz login, então entra")
	void specialCharactersArriveUntouched() throws Exception {
		// Arrange
		String special = "a&b+c%20 d %zz & + " + UUID.randomUUID();
		saveAdministrator(special);

		// Act
		var result = login(address, USERNAME, special);

		// Assert
		result.andExpect(status().isNoContent());
	}

	private static String withoutTimestamp(MockHttpServletResponse response) throws Exception {
		return response.getContentAsString(java.nio.charset.StandardCharsets.UTF_8)
				.replaceFirst("\"timestamp\":\"[^\"]+\"", "");
	}
}
