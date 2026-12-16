package com.santosediego.donorregistry.settings.resources;

import static com.santosediego.donorregistry.support.ErrorAssertions.assertFieldErrors;
import static com.santosediego.donorregistry.support.ErrorAssertions.assertStandardError;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTimeout;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import com.jayway.jsonpath.JsonPath;
import com.santosediego.donorregistry.settings.dto.SettingsDTO;
import com.santosediego.donorregistry.settings.dto.SettingsRequestDTO;
import com.santosediego.donorregistry.support.LoginApiTestSupport;

import jakarta.servlet.http.Cookie;
import tools.jackson.databind.json.JsonMapper;

/**
 * GET and PUT /settings, with a real login and the CSRF token typed by hand (csrf() of Spring
 * Security Test would change the token repository of the context shared with CsrfApiTest).
 * The H2 is shared, so the single row is emptied before and after each test. All data is fictitious.
 */
class SettingsApiTest extends LoginApiTestSupport {

	private static final String PATH = "/settings";
	private static final String TOKEN = "token-de-teste";

	private static final String NAME = "Associação Fictícia São João do Açaí";
	private static final String PHONE = "34999990000";
	private static final String EMAIL = "contato@exemplo.org";

	private static final String NAME_REQUIRED = "O nome é obrigatório.";
	private static final String NAME_TOO_LONG = "O nome deve ter no máximo 120 caracteres.";
	private static final String NAME_WITH_CONTROL = "O nome não pode ter quebra de linha, tabulação ou outros caracteres de controle.";
	// Not a field message: marks the case in which the whole request is refused (see invalidValuesAreRefusedAndNothingIsSaved)
	private static final String NULL_CHARACTER = "caractere nulo";
	private static final String PHONE_INVALID = "O telefone deve conter 10 ou 11 números.";
	private static final String EMAIL_INVALID = "E-mail inválido.";
	private static final String EMAIL_TOO_LONG = "O e-mail deve ter no máximo 120 caracteres.";

	@Autowired
	private JdbcTemplate jdbc;
	@Autowired
	private JsonMapper mapper;

	@BeforeEach
	@AfterEach
	void emptyTheRow() {
		// Puts the row back if a test deleted it
		if (rows() == 0) {
			jdbc.update("INSERT INTO tb_entity_settings (created_at) VALUES (CURRENT_TIMESTAMP)");
		}
		jdbc.update("UPDATE tb_entity_settings SET name = NULL, phone = NULL, email = NULL, updated_at = NULL");
	}

	private int rows() {
		return jdbc.queryForObject("SELECT COUNT(*) FROM tb_entity_settings", Integer.class);
	}

	private Map<String, Object> savedRow() {
		return jdbc.queryForMap("SELECT name, phone, email, updated_at FROM tb_entity_settings");
	}

	private void assertNothingSaved() {
		assertThat(savedRow().values()).containsOnlyNulls();
	}

	private static Map<String, Object> body(Object name, Object phone, Object email) {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("name", name);
		body.put("phone", phone);
		body.put("email", email);
		return body;
	}

	private static MockHttpServletRequestBuilder putWithToken(String rawBody) {
		return put(PATH).cookie(new Cookie("XSRF-TOKEN", TOKEN)).header("X-XSRF-TOKEN", TOKEN)
				.contentType(MediaType.APPLICATION_JSON).content(rawBody);
	}

	private ResultActions save(MockHttpSession session, Map<String, Object> body) throws Exception {
		return mockMvc.perform(putWithToken(mapper.writeValueAsString(body)).session(session));
	}

	private static Map<String, Object> json(ResultActions result) throws Exception {
		return JsonPath.read(result.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8), "$");
	}

	private Map<String, Object> read(MockHttpSession session) throws Exception {
		ResultActions result = get(PATH, session);
		result.andExpect(status().isOk());
		return json(result);
	}

	@Test
	@DisplayName("E-1: Dado ninguém logado, quando chama GET e PUT (com o token CSRF), então os dois recebem 401 e nada é gravado")
	void withoutLoginBothRoutesAnswer401() throws Exception {
		// Arrange
		String rawBody = mapper.writeValueAsString(body(NAME, PHONE, EMAIL));
		Instant before = Instant.now();

		// Act
		var read = mockMvc.perform(MockMvcRequestBuilders.get(PATH));
		var write = mockMvc.perform(putWithToken(rawBody));

		// Assert
		assertStandardError(read, 401, "Não autorizado", "Autenticação necessária.", PATH, before, Instant.now());
		assertStandardError(write, 401, "Não autorizado", "Autenticação necessária.", PATH, before, Instant.now());
		assertNothingSaved();
	}

	@Test
	@DisplayName("E-1: Dado um usuário logado, quando faz PUT sem o token CSRF, então 403 e nada é gravado")
	void putWithoutTheCsrfTokenIsRefused() throws Exception {
		// Arrange
		MockHttpSession session = loggedInSession();
		String rawBody = mapper.writeValueAsString(body(NAME, PHONE, EMAIL));
		Instant before = Instant.now();

		// Act
		var result = mockMvc.perform(put(PATH).session(session).contentType(MediaType.APPLICATION_JSON).content(rawBody));

		// Assert
		assertStandardError(result, 403, "Acesso negado",
				"Requisição recusada: token de segurança ausente ou inválido.", PATH, before, Instant.now());
		assertNothingSaved();
	}

	@Test
	@DisplayName("E-2: Dado que nada foi salvo, quando faz GET, então 200 com os quatro campos nulos e sem id")
	void beforeAnySaveEverythingIsNull() throws Exception {
		// Arrange
		MockHttpSession session = loggedInSession();

		// Act
		Map<String, Object> settings = read(session);

		// Assert
		assertThat(settings).containsOnlyKeys("name", "phone", "email", "updatedAt", "hasLogo");
		assertThat(settings).containsEntry("hasLogo", false);
		assertThat(settings).containsEntry("name", null).containsEntry("phone", null).containsEntry("email", null)
				.containsEntry("updatedAt", null);
	}

	@Test
	@DisplayName("E-3: Dado um PUT, quando lê, repete e substitui, então grava igual, repetir não muda updatedAt e o que faltar é apagado")
	void putReplacesEverything() throws Exception {
		// Arrange
		MockHttpSession session = loggedInSession();
		Instant before = Instant.now().truncatedTo(ChronoUnit.MICROS);

		// Act
		ResultActions first = save(session, body(NAME, PHONE, EMAIL));
		Map<String, Object> afterFirst = read(session);
		ResultActions identical = save(session, body(NAME, PHONE, EMAIL));
		Map<String, Object> afterIdentical = read(session);
		ResultActions second = save(session, Map.of("name", "Outra Entidade Fictícia"));
		Map<String, Object> afterSecond = read(session);

		// Assert
		first.andExpect(status().isOk());
		assertThat(json(first)).containsEntry("name", NAME).containsEntry("phone", PHONE).containsEntry("email", EMAIL);
		assertThat(Instant.parse((String) json(first).get("updatedAt"))).isBetween(before, Instant.now());
		assertThat(afterFirst).containsEntry("name", NAME).containsEntry("phone", PHONE).containsEntry("email", EMAIL);
		identical.andExpect(status().isOk());
		assertThat(afterIdentical.get("updatedAt")).isEqualTo(afterFirst.get("updatedAt"));
		second.andExpect(status().isOk());
		assertThat(afterSecond).containsEntry("name", "Outra Entidade Fictícia").containsEntry("phone", null)
				.containsEntry("email", null);
		assertThat(Instant.parse((String) afterSecond.get("updatedAt")))
				.isAfter(Instant.parse((String) afterFirst.get("updatedAt")));
	}

	@Test
	@DisplayName("E-4: Dado espaços, tab, quebra de linha e espaço não separável nas pontas, quando grava, então são aparados e opcional em branco vira nulo")
	void trimsTheEndsAndTurnsBlankIntoNull() throws Exception {
		// Arrange
		MockHttpSession session = loggedInSession();

		// Act
		ResultActions padded = save(session, body("\u00A0 \t" + NAME + " \u00A0\n", " " + PHONE + "\t", "  " + EMAIL + "\r\n"));
		Map<String, Object> afterPadded = read(session);
		ResultActions blank = save(session, body(NAME, "   ", "\u00A0\n"));
		Map<String, Object> afterBlank = savedRow();
		ResultActions empty = save(session, body(NAME, "", ""));
		Map<String, Object> afterEmpty = savedRow();

		// Assert
		padded.andExpect(status().isOk());
		assertThat(afterPadded).containsEntry("name", NAME).containsEntry("phone", PHONE).containsEntry("email", EMAIL);
		blank.andExpect(status().isOk());
		assertThat(afterBlank.get("phone")).isNull();
		assertThat(afterBlank.get("email")).isNull();
		empty.andExpect(status().isOk());
		assertThat(afterEmpty.get("phone")).isNull();
		assertThat(afterEmpty.get("email")).isNull();
	}

	static Stream<Arguments> invalidValues() {
		return Stream.of(
				invalid("nome nulo", "name", null, NAME_REQUIRED),
				invalid("nome vazio", "name", "", NAME_REQUIRED),
				invalid("nome só com espaços", "name", "   ", NAME_REQUIRED),
				invalid("nome só com espaço não separável", "name", "\u00A0\u00A0", NAME_REQUIRED),
				invalid("nome com 121 caracteres", "name", "n".repeat(121), NAME_TOO_LONG),
				invalid("nome com quebra de linha no meio", "name", "Entidade\nFictícia", NAME_WITH_CONTROL),
				invalid("nome com tab no meio", "name", "Entidade\tFictícia", NAME_WITH_CONTROL),
				invalid("nome com caractere nulo", "name", "Entidade\u0000Fictícia", NULL_CHARACTER),
				invalid("nome com separador de linha Unicode", "name", "Entidade\u2028Fictícia", NAME_WITH_CONTROL),
				invalid("telefone com letra", "phone", "3499999000a", PHONE_INVALID),
				invalid("telefone com máscara", "phone", "(34) 99191-0000", PHONE_INVALID),
				invalid("telefone com 9 dígitos", "phone", "999990000", PHONE_INVALID),
				invalid("telefone com 12 dígitos", "phone", "349999900001", PHONE_INVALID),
				invalid("e-mail sem @", "email", "contato.exemplo.org", EMAIL_INVALID),
				invalid("e-mail sem ponto no domínio", "email", "a@b", EMAIL_INVALID),
				invalid("e-mail com dois @", "email", "a@@exemplo.org", EMAIL_INVALID),
				invalid("e-mail com ponto logo depois do @", "email", "a@.exemplo.org", EMAIL_INVALID),
				invalid("e-mail com dois pontos seguidos", "email", "a@exemplo..org", EMAIL_INVALID),
				invalid("e-mail terminado em ponto", "email", "a@exemplo.org.", EMAIL_INVALID),
				invalid("e-mail com espaço", "email", "con tato@exemplo.org", EMAIL_INVALID),
				invalid("e-mail com caractere de controle", "email", "contato@exem\u0001plo.org", EMAIL_INVALID),
				invalid("e-mail com 121 caracteres", "email", "a".repeat(109) + "@exemplo.org", EMAIL_TOO_LONG));
	}

	private static Arguments invalid(String label, String field, String value, String message) {
		return Arguments.of(Named.of(label, field), value, message);
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("invalidValues")
	@DisplayName("E-5 e E-6: Dado um valor inválido, quando faz PUT, então 400 no campo e nada é gravado")
	void invalidValuesAreRefusedAndNothingIsSaved(String field, String value, String message) throws Exception {
		// Arrange
		MockHttpSession session = loggedInSession();
		Map<String, Object> body = body(NAME, PHONE, EMAIL);
		body.put(field, value);
		Instant before = Instant.now();

		// Act
		ResultActions result = save(session, body);

		// Assert
		if (message.equals(NULL_CHARACTER)) {
			// Part 12: the contract changed on purpose. The null character is refused before the validation
			// of the fields: a standard error, with no field
			assertStandardError(result, 400, "Requisição inválida",
					"O texto enviado contém um caractere inválido (caractere nulo).", PATH, before, Instant.now());
		} else {
			assertStandardError(result, 400, "Dados inválidos", "Há campos com valores inválidos.", PATH, before,
					Instant.now());
			assertFieldErrors(result, Map.of(field, message));
		}
		assertNothingSaved();
	}

	static Stream<Arguments> valuesAtTheLimit() {
		return Stream.of(
				Arguments.of(Named.of("nome com 1 caractere", "name"), "N"),
				Arguments.of(Named.of("nome com 120 caracteres", "name"), "n".repeat(120)),
				Arguments.of(Named.of("telefone com 10 dígitos", "phone"), "3433330000"),
				Arguments.of(Named.of("telefone com 11 dígitos", "phone"), PHONE),
				Arguments.of(Named.of("e-mail com 120 caracteres", "email"), "a".repeat(108) + "@exemplo.org"));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("valuesAtTheLimit")
	@DisplayName("E-5: Dado um valor no limite, quando faz PUT, então é aceito e gravado")
	void valuesAtTheLimitAreAccepted(String field, String value) throws Exception {
		// Arrange
		MockHttpSession session = loggedInSession();
		Map<String, Object> body = body(NAME, PHONE, EMAIL);
		body.put(field, value);

		// Act
		ResultActions result = save(session, body);

		// Assert
		result.andExpect(status().isOk());
		assertThat(savedRow().get(field)).isEqualTo(value);
	}

	static Stream<Named<String>> hostileEmails() {
		return Stream.of(
				Named.of("50 mil vezes a@", "a@".repeat(50_000)),
				Named.of("domínio com 50 mil pontos e um @ no fim", "a@" + "a.".repeat(50_000) + "a@"),
				Named.of("100 mil letras sem @", "a".repeat(100_000)),
				// Under the 64 KiB limit of the body (about 60 KB), so the regex is still exercised by the API
				Named.of("30 mil vezes a@, abaixo do limite do corpo", "a@".repeat(30_000)));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("hostileEmails")
	@DisplayName("Dado um e-mail enorme e hostil, quando faz PUT, então responde 400 rápido (a expressão regular é linear)")
	void aHugeEmailIsRefusedQuickly(String email) throws Exception {
		// Arrange
		MockHttpSession session = loggedInSession();

		// Act
		ResultActions result = assertTimeout(Duration.ofSeconds(3), () -> save(session, body(NAME, PHONE, email)));

		// Assert
		if (email.length() > 64 * 1024) {
			// Part 12: the contract changed on purpose. A body above 64 KiB gets a 413 before the validator
			result.andExpect(status().isContentTooLarge());
		} else {
			result.andExpect(status().isBadRequest());
		}
		assertNothingSaved();
	}

	@Test
	@DisplayName("E-7: Dado um corpo com id, singleton e datas, quando faz PUT, então são ignorados")
	void unknownFieldsAreIgnored() throws Exception {
		// Arrange
		MockHttpSession session = loggedInSession();
		String columns = "SELECT id, singleton, created_at FROM tb_entity_settings";
		Map<String, Object> before = jdbc.queryForMap(columns);
		Map<String, Object> body = body(NAME, PHONE, EMAIL);
		body.put("id", 999);
		body.put("singleton", 2);
		body.put("createdAt", "2000-01-01T00:00:00Z");
		body.put("updatedAt", "2000-01-01T00:00:00Z");

		// Act
		ResultActions result = save(session, body);

		// Assert
		result.andExpect(status().isOk());
		assertThat(jdbc.queryForMap(columns)).isEqualTo(before);
		assertThat(rows()).isEqualTo(1);
		assertThat(Instant.parse((String) json(result).get("updatedAt"))).isAfter(Instant.parse("2001-01-01T00:00:00Z"));
	}

	@Test
	@DisplayName("E-9: Dado um JSON malformado, quando faz PUT, então 400 e nada é gravado")
	void malformedJsonIsRefused() throws Exception {
		// Arrange
		MockHttpSession session = loggedInSession();
		Instant before = Instant.now();

		// Act
		var result = mockMvc.perform(putWithToken("{\"name\": ").session(session));

		// Assert
		assertStandardError(result, 400, "Requisição inválida",
				"Corpo da requisição inválido. Verifique o JSON e as datas enviadas.", PATH, before, Instant.now());
		assertNothingSaved();
	}

	@Test
	@ExtendWith(OutputCaptureExtension.class)
	@DisplayName("E-11: Dado gravação, recusa e leitura, quando olha o log e o toString, então nome, telefone e e-mail não aparecem")
	void theValuesNeverReachTheLog(CapturedOutput output) throws Exception {
		// Arrange
		MockHttpSession session = loggedInSession();
		String name = "Entidade Sigilosa Qzxv";
		String phone = "34987650123";
		String email = "sigilo.qzxv@exemplo.org";

		// Act
		save(session, body(name, phone, email)).andExpect(status().isOk());
		save(session, body(name, phone + "999", email)).andExpect(status().isBadRequest());
		read(session);
		String texts = new SettingsRequestDTO(name, phone, email).toString()
				+ new SettingsDTO(name, phone, email, null, false).toString();

		// Assert
		assertThat(output.getAll()).contains("Settings updated").doesNotContain(name, phone, email);
		assertThat(texts).doesNotContain(name, phone, email);
	}

	@Test
	@ExtendWith(OutputCaptureExtension.class)
	@DisplayName("S-1: Dado que a linha foi apagada no banco, quando lê ou grava, então 500, o log explica e a linha não é recriada")
	void aMissingRowIsAnErrorAndIsNotRecreated(CapturedOutput output) throws Exception {
		// Arrange
		MockHttpSession session = loggedInSession();
		jdbc.update("DELETE FROM tb_entity_settings");
		Instant before = Instant.now();

		// Act
		ResultActions read = get(PATH, session);
		ResultActions write = save(session, body(NAME, PHONE, EMAIL));

		// Assert
		String message = "Erro inesperado. Tente novamente mais tarde.";
		assertStandardError(read, 500, "Erro interno", message, PATH, before, Instant.now());
		assertStandardError(write, 500, "Erro interno", message, PATH, before, Instant.now());
		assertThat(output.getAll()).contains("The row of tb_entity_settings is missing");
		assertThat(rows()).isZero();
	}
}
