package com.santosediego.donorregistry.auth.resources;

import static com.santosediego.donorregistry.support.ErrorAssertions.assertStandardError;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;
import com.santosediego.donorregistry.auth.repositories.UserAccountRepository;
import com.santosediego.donorregistry.auth.services.PasswordHasher;
import com.santosediego.donorregistry.auth.services.SetupCodeCheck;
import com.santosediego.donorregistry.auth.services.SetupCodeFile;
import com.santosediego.donorregistry.auth.services.SetupCodeVerifier;
import com.santosediego.donorregistry.auth.services.UserAccountFactory;
import com.santosediego.donorregistry.support.FirstUseApiTestSupport;
import com.santosediego.donorregistry.support.TestPasswords;
import com.santosediego.donorregistry.support.TestSetupCodes;

import tools.jackson.databind.json.JsonMapper;

/** POST /setup/code/verify: checks the setup code and creates nothing. */
@ExtendWith(OutputCaptureExtension.class)
class SetupCodeVerifyApiTest extends FirstUseApiTestSupport {

	private static final String VERIFY = SETUP + "/code/verify";

	@Autowired
	SetupCodeVerifyApiTest(MockMvc mockMvc, SetupCodeVerifier verifier, UserAccountRepository accounts,
			SetupCodeFile codeFile, JsonMapper jsonMapper) {
		super(mockMvc, verifier, accounts, codeFile, jsonMapper);
	}

	static Stream<Arguments> waysToTypeTheRightCode() {
		return Stream.of(
				Arguments.of(Named.of("como é mostrado, com hífen", (UnaryOperator<String>) TestSetupCodes::hyphenated)),
				Arguments.of(Named.of("sem hífen", (UnaryOperator<String>) c -> c)),
				Arguments.of(Named.of("em minúsculas", (UnaryOperator<String>) c -> TestSetupCodes.hyphenated(c).toLowerCase())),
				Arguments.of(Named.of("com espaços nas pontas e no meio", (UnaryOperator<String>) c -> "  " + c.substring(0, 4) + "  " + c.substring(4) + " ")),
				Arguments.of(Named.of("com tabulação", (UnaryOperator<String>) c -> c.substring(0, 4) + "\t" + c.substring(4))));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("waysToTypeTheRightCode")
	@DisplayName("Dado o código certo digitado de formas diferentes, quando confere, então aceita sem criar nada")
	void acceptsTheRightCodeHoweverItIsTyped(UnaryOperator<String> typing) throws Exception {
		// Arrange
		String typed = typing.apply(code);

		// Act
		ResultActions result = verify(typed);

		// Assert
		result.andExpect(status().isNoContent());
		assertThat(result.andReturn().getResponse().getContentAsString()).isEmpty();
		assertThat(accounts.count()).isZero();
	}

	@Test
	@DisplayName("Dado códigos errados seguidos, quando confere, então as tentativas restantes diminuem e o 5º erro já bloqueia com Retry-After")
	void attemptsLeftShrinkAndTheFifthWrongCodeBlocks() throws Exception {
		// Arrange
		int[] expectedLeft = { 4, 3, 2, 1 };

		// Act and Assert
		for (int left : expectedLeft) {
			Instant before = Instant.now();
			ResultActions result = verify(wrongCode());
			Instant after = Instant.now();
			assertStandardError(result, 403, "Código incorreto", "Código de configuração incorreto. "
					+ (left == 1 ? "Resta 1 tentativa." : "Restam " + left + " tentativas."), VERIFY, before, after);
			result.andExpect(jsonPath("$.attemptsLeft").value(left));
		}
		Instant before = Instant.now();
		ResultActions blocked = verify(wrongCode());
		Instant after = Instant.now();
		assertStandardError(blocked, 429, "Muitas tentativas",
				"Muitas tentativas incorretas. Tente de novo em 5 minutos.", VERIFY, before, after);
		blocked.andExpect(header().string("Retry-After", "300"));
	}

	@Test
	@DisplayName("Dado o bloqueio, quando confere o código certo, então também recusa com 429, e o Retry-After diminui com o tempo")
	void rightCodeIsRefusedWhileBlocked() throws Exception {
		// Arrange
		for (int i = 0; i < 5; i++) {
			verify(wrongCode());
		}

		// Act
		ResultActions immediately = verify(code);
		advanceClock(Duration.ofMinutes(1));
		ResultActions oneMinuteLater = verify(code);

		// Assert
		immediately.andExpect(status().isTooManyRequests()).andExpect(header().string("Retry-After", "300"));
		oneMinuteLater.andExpect(status().isTooManyRequests()).andExpect(header().string("Retry-After", "240"));
		advanceClock(Duration.ofMinutes(5));
		verify(code).andExpect(status().isNoContent());
	}

	static Stream<Arguments> validJsonThatIsNotTheCode() {
		return Stream.of(
				Arguments.of(Named.of("objeto vazio", "{}")),
				Arguments.of(Named.of("campo nulo", "{\"setupCode\":null}")),
				Arguments.of(Named.of("campo vazio", "{\"setupCode\":\"\"}")),
				Arguments.of(Named.of("só espaços", "{\"setupCode\":\"      \"}")),
				Arguments.of(Named.of("emoji", "{\"setupCode\":\"😀😀😀😀\"}")),
				Arguments.of(Named.of("caractere de controle", "{\"setupCode\":\"AB\\u0000CD\\u0007EFG\"}")),
				Arguments.of(Named.of("texto gigante", "{\"setupCode\":\"" + "A".repeat(100_000) + "\"}")),
				Arguments.of(Named.of("número no lugar do texto", "{\"setupCode\":12345678}")),
				Arguments.of(Named.of("campo desconhecido no lugar", "{\"codigo\":\"ABCD-EFGH\"}")));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("validJsonThatIsNotTheCode")
	@DisplayName("Dado um JSON válido que não traz o código, quando confere, então responde 403 (nunca 500) e conta como tentativa")
	void validJsonWithoutTheCodeIsAWrongAttempt(String body) throws Exception {
		// Arrange
		// (the counter is at zero)

		// Act
		ResultActions result = postJson(VERIFY, body);

		// Assert
		if (body.length() > 64 * 1024) {
			// Part 12: the contract changed on purpose. A body above 64 KiB gets a 413 before the code is
			// checked, so it does not count: a normal wrong guess still has 4 attempts left
			result.andExpect(status().isContentTooLarge());
			verify(wrongCode()).andExpect(jsonPath("$.attemptsLeft").value(4));
			return;
		}
		if (body.contains("\\u0000")) {
			// Part 12: the contract changed on purpose. The null character is refused in a central place (400)
			// and no guess was checked, so it does not count: a normal wrong guess still has 4 attempts left
			result.andExpect(status().isBadRequest());
			verify(wrongCode()).andExpect(jsonPath("$.attemptsLeft").value(4));
			return;
		}
		result.andExpect(status().isForbidden()).andExpect(jsonPath("$.attemptsLeft").value(4));
		verify(wrongCode()).andExpect(jsonPath("$.attemptsLeft").value(3));
	}

	static Stream<Arguments> unreadableBodies() {
		return Stream.of(
				Arguments.of(Named.of("sem corpo", "")),
				Arguments.of(Named.of("JSON malformado", "{\"setupCode\": ")),
				Arguments.of(Named.of("lista no lugar do objeto", "[\"ABCD-EFGH\"]")),
				Arguments.of(Named.of("null", "null")),
				Arguments.of(Named.of("texto que não é JSON", "ABCD-EFGH")));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("unreadableBodies")
	@DisplayName("Dado um corpo ilegível, quando confere, então responde 400 e não conta como tentativa")
	void unreadableBodyIsBadRequestAndNotAnAttempt(String body) throws Exception {
		// Arrange
		Instant before = Instant.now();

		// Act
		ResultActions result = postJson(VERIFY, body);
		Instant after = Instant.now();

		// Assert
		assertStandardError(result, 400, "Requisição inválida",
				"Corpo da requisição inválido. Verifique o JSON e as datas enviadas.", VERIFY, before, after);
		verify(wrongCode()).andExpect(jsonPath("$.attemptsLeft").value(4));
	}

	@Test
	@DisplayName("Dado um código errado e o certo, quando confere, então nenhum dos dois aparece na resposta nem no log")
	void neitherCodeAppearsInTheResponseOrTheLog(CapturedOutput output) throws Exception {
		// Arrange
		String wrong = wrongCode();

		// Act
		String wrongResponse = verify(wrong).andReturn().getResponse().getContentAsString();
		String rightResponse = verify(code).andReturn().getResponse().getContentAsString();

		// Assert
		assertThat(wrongResponse + rightResponse + output.getAll()).doesNotContain(wrong)
				.doesNotContain(TestSetupCodes.hyphenated(wrong)).doesNotContain(code)
				.doesNotContain(TestSetupCodes.hyphenated(code));
	}

	@Test
	@DisplayName("Dado que já existe administrador, quando confere qualquer código, então responde 404 sem contar tentativa nem registrar nada")
	void answersNotFoundForeverAfterTheAdministratorExists(CapturedOutput output) throws Exception {
		// Arrange
		accounts.save(new UserAccountFactory(new PasswordHasher()).newAccount("admin.teste", TestPasswords.next()));
		String wrong = wrongCode();

		// Act and Assert
		for (String typed : new String[] { code, wrong, "", null }) {
			Instant before = Instant.now();
			ResultActions result = verify(typed);
			Instant after = Instant.now();
			assertStandardError(result, 404, "Recurso não encontrado", "Recurso não encontrado.", VERIFY, before, after);
		}
		assertThat(verifier.check(wrong)).isEqualTo(new SetupCodeCheck.Rejected(4)); // the counter was not touched
		assertThat(output.getAll()).doesNotContain(wrong).doesNotContain(code);
	}

	@Test
	@DisplayName("Dado que nenhum código está carregado, quando confere, então responde 404 igual ao sistema já configurado")
	void answersNotFoundWhenNoCodeIsLoaded() throws Exception {
		// Arrange
		verifier.forget();
		Instant before = Instant.now();

		// Act
		ResultActions result = verify(code);
		Instant after = Instant.now();

		// Assert
		assertStandardError(result, 404, "Recurso não encontrado", "Recurso não encontrado.", VERIFY, before, after);
	}

	@Test
	@DisplayName("Dado um método ou tipo de conteúdo errado, quando chama o verify, então responde 405 ou 415 e não conta tentativa")
	void wrongMethodOrContentTypeIsNotAnAttempt() throws Exception {
		// Arrange
		String body = json(verifyBody(wrongCode()));

		// Act
		ResultActions wrongMethod = mockMvc.perform(get(VERIFY));
		ResultActions wrongContentType = mockMvc
				.perform(post(VERIFY).contentType(MediaType.TEXT_PLAIN).content(body));

		// Assert
		wrongMethod.andExpect(status().isMethodNotAllowed());
		wrongContentType.andExpect(status().isUnsupportedMediaType());
		String left = verify(wrongCode()).andReturn().getResponse().getContentAsString();
		assertThat(JsonPath.<Integer>read(left, "$.attemptsLeft")).isEqualTo(4);
	}
}
