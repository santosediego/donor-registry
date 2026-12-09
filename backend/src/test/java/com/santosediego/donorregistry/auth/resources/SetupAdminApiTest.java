package com.santosediego.donorregistry.auth.resources;

import static com.santosediego.donorregistry.support.ErrorAssertions.assertFieldErrorList;
import static com.santosediego.donorregistry.support.ErrorAssertions.assertStandardError;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;
import com.santosediego.donorregistry.auth.entities.UserAccount;
import com.santosediego.donorregistry.auth.repositories.UserAccountRepository;
import com.santosediego.donorregistry.auth.services.PasswordHasher;
import com.santosediego.donorregistry.auth.services.SetupCode;
import com.santosediego.donorregistry.auth.services.SetupCodeCheck;
import com.santosediego.donorregistry.auth.services.SetupCodeFile;
import com.santosediego.donorregistry.auth.services.SetupCodeVerifier;
import com.santosediego.donorregistry.support.FirstUseApiTestSupport;
import com.santosediego.donorregistry.support.TestPasswords;
import com.santosediego.donorregistry.support.TestSetupCodes;

import tools.jackson.databind.json.JsonMapper;

/** POST /setup/admin: checks the code, then creates the only administrator and closes the first use. */
@ExtendWith(OutputCaptureExtension.class)
class SetupAdminApiTest extends FirstUseApiTestSupport {

	private static final String ADMIN = SETUP + "/admin";
	private static final String USERNAME = "Admin.Teste";

	private final PasswordHasher hasher = new PasswordHasher();

	@Autowired
	SetupAdminApiTest(MockMvc mockMvc, SetupCodeVerifier verifier, UserAccountRepository accounts,
			SetupCodeFile codeFile, JsonMapper jsonMapper) {
		super(mockMvc, verifier, accounts, codeFile, jsonMapper);
	}

	@Test
	@DisplayName("Dado o código certo e dados válidos, quando cria o administrador, então responde 201 só com o id e o código de recuperação e grava uma conta com os hashes")
	void createsTheAdministrator(CapturedOutput output) throws Exception {
		// Arrange
		String password = TestPasswords.next();
		codeFile.write(SetupCode.parse(code).orElseThrow());

		// Act
		ResultActions result = createAdmin(TestSetupCodes.hyphenated(code), USERNAME, password);

		// Assert
		result.andExpect(status().isCreated());
		String body = result.andReturn().getResponse().getContentAsString();
		List<UserAccount> saved = accounts.findAll();
		assertThat(saved).hasSize(1);
		UserAccount account = saved.get(0);
		assertThat(JsonPath.<Map<String, Object>>read(body, "$")).containsOnlyKeys("id", "recoveryCode");
		assertThat(JsonPath.<Number>read(body, "$.id").longValue()).isEqualTo(account.getId());
		// K-4: the recovery code is shown here, once; the database keeps only its hash
		String recoveryCode = JsonPath.read(body, "$.recoveryCode");
		assertThat(result.andReturn().getResponse().getHeader("Cache-Control")).contains("no-store");
		assertThat(recoveryCode).matches("[0-9A-HJKMNP-TV-Z]{4}(-[0-9A-HJKMNP-TV-Z]{4}){3}");
		assertThat(account.getRecoveryCodeHash()).isNotNull().doesNotContain(recoveryCode)
				.doesNotContain(recoveryCode.replace("-", ""));
		assertThat(hasher.matches(recoveryCode.replace("-", ""), account.getRecoveryCodeHash())).isTrue();
		assertThat(body).doesNotContain(password).doesNotContain(account.getPasswordHash())
				.doesNotContain(account.getRecoveryCodeHash()).doesNotContain("admin.teste");
		assertThat(account.getUsername()).isEqualTo("admin.teste");
		assertThat(account.getPasswordHash()).isNotEqualTo(password);
		assertThat(hasher.matches(password, account.getPasswordHash())).isTrue();
		assertThat(output.getAll()).contains("Administrator created (id=" + account.getId() + ")")
				.doesNotContain(password).doesNotContain("admin.teste").doesNotContain(code)
				.doesNotContain(TestSetupCodes.hyphenated(code)).doesNotContain(recoveryCode)
				.doesNotContain(recoveryCode.replace("-", ""));
	}

	@Test
	@DisplayName("Dado o administrador criado, quando termina, então o arquivo do código foi apagado e o verificador esqueceu o código")
	void afterCreatingTheCodeIsGone() throws Exception {
		// Arrange
		codeFile.write(SetupCode.parse(code).orElseThrow());
		assertThat(codeFile.path()).exists();

		// Act
		createAdmin(code, USERNAME, TestPasswords.next()).andExpect(status().isCreated());

		// Assert
		assertThat(codeFile.path()).doesNotExist();
		assertThat(verifier.check(code)).isEqualTo(new SetupCodeCheck.Unavailable());
	}

	@Test
	@DisplayName("Dado o administrador criado, quando olha a resposta, então não há cookie nem sessão")
	void creatingTheAdministratorDoesNotLogIn() throws Exception {
		// Arrange
		String password = TestPasswords.next();

		// Act
		ResultActions result = createAdmin(code, USERNAME, password);

		// Assert
		result.andExpect(status().isCreated());
		assertThat(result.andReturn().getResponse().getHeaders("Set-Cookie")).isEmpty();
		assertThat(result.andReturn().getRequest().getSession(false)).isNull();
	}

	@Test
	@DisplayName("Dado o código definido por SETUP_CODE (sem arquivo), quando cria o administrador, então funciona e não reclama do arquivo")
	void worksWhenThereIsNoCodeFile(CapturedOutput output) throws Exception {
		// Arrange
		assertThat(codeFile.path()).doesNotExist();

		// Act
		ResultActions result = createAdmin(code, USERNAME, TestPasswords.next());

		// Assert
		result.andExpect(status().isCreated());
		assertThat(accounts.count()).isEqualTo(1);
		assertThat(output.getAll()).doesNotContain("Could not delete");
	}

	@Test
	@DisplayName("Dado que o arquivo do código não pode ser apagado, quando cria o administrador, então ele continua criado e o aviso no log não traz valores")
	void administratorStaysCreatedWhenTheFileCannotBeDeleted(CapturedOutput output) throws Exception {
		// Arrange
		String password = TestPasswords.next();
		// A folder with something inside, where the file should be: deleting it fails for real
		Path blocker = codeFile.path();
		Files.createDirectories(blocker);
		Files.writeString(blocker.resolve("inside.txt"), "x");

		try {
			// Act
			ResultActions result = createAdmin(code, USERNAME, password);

			// Assert
			result.andExpect(status().isCreated());
			assertThat(accounts.count()).isEqualTo(1);
			assertThat(output.getAll()).contains("Could not delete the setup code file").contains("Administrator created")
					.doesNotContain(password).doesNotContain("admin.teste").doesNotContain(code);
			assertThat(verifier.check(code)).isEqualTo(new SetupCodeCheck.Unavailable());
		} finally {
			Files.deleteIfExists(blocker.resolve("inside.txt"));
			Files.deleteIfExists(blocker);
		}
	}

	@Test
	@DisplayName("Dado um código errado, quando cria o administrador, então responde 403, não cria nada e não repete o que foi digitado")
	void wrongCodeCreatesNothing() throws Exception {
		// Arrange
		String wrong = wrongCode();
		String password = TestPasswords.next();
		Instant before = Instant.now();

		// Act
		ResultActions result = createAdmin(wrong, USERNAME, password);
		Instant after = Instant.now();

		// Assert
		assertStandardError(result, 403, "Código incorreto", "Código de configuração incorreto. Restam 4 tentativas.",
				ADMIN, before, after);
		result.andExpect(jsonPath("$.attemptsLeft").value(4));
		String body = result.andReturn().getResponse().getContentAsString();
		assertThat(body).doesNotContain(wrong).doesNotContain(password).doesNotContain("admin.teste");
		assertThat(accounts.count()).isZero();
	}

	@Test
	@DisplayName("Dado um código errado e dados inválidos, quando cria o administrador, então o código é conferido primeiro: responde 403 e não revela as regras da política")
	void theCodeIsCheckedBeforeThePolicy() throws Exception {
		// Arrange
		String wrong = wrongCode();

		// Act
		ResultActions result = createAdmin(wrong, "ab", "curta");

		// Assert
		result.andExpect(status().isForbidden()).andExpect(jsonPath("$.attemptsLeft").value(4));
		assertThat(result.andReturn().getResponse().getContentAsString()).doesNotContain("senha")
				.doesNotContain("usuário");
		assertThat(accounts.count()).isZero();
	}

	@Test
	@DisplayName("Dado três erros no verify e dois no admin, quando conta, então o mesmo contador bloqueia no segundo erro do admin")
	void verifyAndAdminShareOneCounter() throws Exception {
		// Arrange
		for (int i = 0; i < 3; i++) {
			verify(wrongCode()).andExpect(status().isForbidden());
		}

		// Act
		ResultActions fourth = createAdmin(wrongCode(), USERNAME, TestPasswords.next());
		ResultActions fifth = createAdmin(wrongCode(), USERNAME, TestPasswords.next());

		// Assert
		fourth.andExpect(status().isForbidden()).andExpect(jsonPath("$.attemptsLeft").value(1));
		fifth.andExpect(status().isTooManyRequests()).andExpect(header().string("Retry-After", "300"));
		createAdmin(code, USERNAME, TestPasswords.next()).andExpect(status().isTooManyRequests());
		assertThat(accounts.count()).isZero();
	}

	static Stream<Arguments> invalidAccountData() {
		return Stream.of(
				Arguments.of("senha curta", "admin.teste", "curta-demais",
						List.of(Map.entry("password", "A senha deve ter pelo menos 15 caracteres."))),
				Arguments.of("senha igual ao usuário", "administrador.teste", "administrador.teste",
						List.of(Map.entry("password", "A senha não pode ser igual ao nome de usuário."))),
				Arguments.of("senha com espaço na ponta", "admin.teste", " uma frase de teste longa ",
						List.of(Map.entry("password", "A senha não pode começar nem terminar com espaço."))),
				Arguments.of("usuário com símbolos", "adm!n@teste", "uma frase de teste longa",
						List.of(Map.entry("username",
								"O nome de usuário aceita apenas letras sem acento, números, ponto, hífen e sublinhado."))),
				Arguments.of("usuário com 31 caracteres", "a".repeat(31), "uma frase de teste longa",
						List.of(Map.entry("username", "O nome de usuário deve ter entre 3 e 30 caracteres."))),
				Arguments.of("usuário e senha inválidos", "ab", "curta",
						List.of(Map.entry("username", "O nome de usuário deve ter entre 3 e 30 caracteres."),
								Map.entry("password", "A senha deve ter pelo menos 15 caracteres."))));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("invalidAccountData")
	@DisplayName("Dado o código certo e dados reprovados pela política, quando cria, então responde 400 com os erros por campo, sem criar nada e sem repetir a senha")
	void invalidDataIsRefusedAndNeverRepeated(String label, String username, String password, List<Map.Entry<String, String>> errors)
			throws Exception {
		// Arrange
		Instant before = Instant.now();

		// Act
		ResultActions result = createAdmin(code, username, password);
		Instant after = Instant.now();

		// Assert
		assertStandardError(result, 400, "Dados inválidos", "Há campos com valores inválidos.", ADMIN, before, after);
		assertFieldErrorList(result, errors);
		String body = result.andReturn().getResponse().getContentAsString();
		assertThat(body).doesNotContain(password.strip()).doesNotContain(code);
		assertThat(accounts.count()).isZero();
	}

	@Test
	@DisplayName("Dado dados inválidos com o código certo repetidas vezes, quando cria, então nunca conta como erro nem consome o código")
	void invalidDataNeitherCountsNorUsesTheCodeUp() throws Exception {
		// Arrange
		// (the right code clears the counter each time, so only the counter right after a request shows a miscount)

		// Act and Assert
		for (int i = 0; i < 10; i++) {
			createAdmin(code, "ab", "curta").andExpect(status().isBadRequest());
			assertThat(verifier.check(wrongCode())).isEqualTo(new SetupCodeCheck.Rejected(4));
		}
		verify(code).andExpect(status().isNoContent());
		createAdmin(code, USERNAME, TestPasswords.next()).andExpect(status().isCreated());
	}

	@Test
	@DisplayName("Dado usuário ou senha ausentes com o código certo, quando cria, então responde 400 pedindo os campos")
	void missingUsernameAndPasswordAreValidationErrors() throws Exception {
		// Arrange
		String body = "{\"setupCode\":\"" + code + "\"}";

		// Act
		ResultActions result = postJson(ADMIN, body);

		// Assert
		result.andExpect(status().isBadRequest());
		assertFieldErrorList(result, List.of(Map.entry("username", "O nome de usuário é obrigatório."),
				Map.entry("password", "A senha é obrigatória.")));
		assertThat(accounts.count()).isZero();
	}

	@Test
	@DisplayName("Dado o usuário com maiúsculas e espaços nas pontas, quando cria, então guarda em minúsculas e sem espaços")
	void usernameIsNormalizedWhenSaved() throws Exception {
		// Arrange
		String typed = "  Admin.Teste  ";

		// Act
		ResultActions result = createAdmin(code, typed, TestPasswords.next());

		// Assert
		result.andExpect(status().isCreated());
		assertThat(accounts.findAll()).singleElement().extracting(UserAccount::getUsername).isEqualTo("admin.teste");
	}

	@ParameterizedTest(name = "código {0}")
	@MethodSource("typedCodesAfterTheAdministratorExists")
	@DisplayName("Dado que já existe administrador, quando tenta criar outro com qualquer código, então responde 404 sem contar tentativa e sem registrar nada")
	void closedForeverAfterTheAdministratorExists(String which, CapturedOutput output) throws Exception {
		// Arrange
		createAdmin(code, USERNAME, TestPasswords.next()).andExpect(status().isCreated());
		verifier.use(SetupCode.parse(code).orElseThrow()); // even with a code loaded again, the answer is 404
		String typed = switch (which) {
		case "certo" -> code;
		case "errado" -> wrongCode();
		default -> "";
		};
		String password = TestPasswords.next();
		int logBefore = output.getAll().length();
		Instant before = Instant.now();

		// Act
		ResultActions result = createAdmin(typed, "outro.usuario", password);
		Instant after = Instant.now();

		// Assert
		assertStandardError(result, 404, "Recurso não encontrado", "Recurso não encontrado.", ADMIN, before, after);
		assertThat(accounts.count()).isEqualTo(1);
		assertThat(output.getAll().substring(logBefore)).doesNotContain(password).doesNotContain("outro.usuario");
		assertThat(verifier.check(wrongCode())).isEqualTo(new SetupCodeCheck.Rejected(4));
	}

	static Stream<String> typedCodesAfterTheAdministratorExists() {
		return Stream.of("certo", "errado", "vazio");
	}

	@Test
	@DisplayName("Dado um JSON malformado com senha e código no meio, quando cria, então responde 400 sem repetir o texto, na resposta nem no log")
	void malformedJsonIsNeverEchoed(CapturedOutput output) throws Exception {
		// Arrange
		String password = "senha-secreta-que-nao-pode-vazar";
		String malformed = "{\"setupCode\":\"" + code + "\",\"username\":\"admin.teste\",\"password\":\"" + password
				+ "\",,}";

		// Act
		ResultActions result = postJson(ADMIN, malformed);

		// Assert
		result.andExpect(status().isBadRequest());
		String body = result.andReturn().getResponse().getContentAsString();
		assertThat(body).doesNotContain(password).doesNotContain(code).doesNotContain("admin.teste");
		assertThat(output.getAll()).doesNotContain(password).doesNotContain(code);
		assertThat(accounts.count()).isZero();
		verify(wrongCode()).andExpect(jsonPath("$.attemptsLeft").value(4)); // a malformed body is not an attempt
	}

	@Test
	@DisplayName("Dado um JSON com a senha escrita sem aspas, quando cria, então o erro do leitor de JSON (que cita o texto) não chega na resposta nem no log")
	void unquotedTokenIsNeverEchoed(CapturedOutput output) throws Exception {
		// Arrange
		// The JSON reader names the unexpected token in its own message: that message must not be passed on
		String password = "SenhaSecretaSemAspas123";
		String malformed = "{\"setupCode\":\"" + code + "\",\"password\": " + password + "}";

		// Act
		ResultActions result = postJson(ADMIN, malformed);

		// Assert
		result.andExpect(status().isBadRequest());
		assertThat(result.andReturn().getResponse().getContentAsString()).doesNotContain(password);
		assertThat(output.getAll()).doesNotContain(password);
	}

	@Test
	@DisplayName("Dado o método GET ou o tipo de conteúdo errado, quando chama o admin, então responde 405 ou 415 e não conta tentativa")
	void wrongMethodOrContentTypeIsNotAnAttempt() throws Exception {
		// Arrange
		String body = json(adminBody(wrongCode(), USERNAME, TestPasswords.next()));

		// Act
		ResultActions wrongMethod = mockMvc.perform(get(ADMIN));
		ResultActions wrongContentType = mockMvc.perform(post(ADMIN).contentType(MediaType.TEXT_PLAIN).content(body));

		// Assert
		wrongMethod.andExpect(status().isMethodNotAllowed());
		wrongContentType.andExpect(status().isUnsupportedMediaType());
		verify(wrongCode()).andExpect(jsonPath("$.attemptsLeft").value(4));
	}
}
