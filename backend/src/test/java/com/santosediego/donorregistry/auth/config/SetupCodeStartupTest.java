package com.santosediego.donorregistry.auth.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ConfigurableApplicationContext;

import com.santosediego.donorregistry.DonorRegistryApplication;
import com.santosediego.donorregistry.auth.repositories.UserAccountRepository;
import com.santosediego.donorregistry.auth.services.PasswordHasher;
import com.santosediego.donorregistry.auth.services.SetupCodeCheck;
import com.santosediego.donorregistry.auth.services.SetupCodeVerifier;
import com.santosediego.donorregistry.auth.services.UserAccountFactory;
import com.santosediego.donorregistry.auth.services.exceptions.InvalidSetupCodeException;
import com.santosediego.donorregistry.auth.services.exceptions.SetupCodeStorageException;
import com.santosediego.donorregistry.support.TestPasswords;
import com.santosediego.donorregistry.support.TestSetupCodes;

/**
 * Starts the real application, as in production (the settings of the tests are left out), with its
 * own database and data folder. Starting again with the same two is a restart.
 */
@ExtendWith(OutputCaptureExtension.class)
class SetupCodeStartupTest {

	private static final String BOX_TITLE = "Registro de Doadores · configuração inicial";
	private static final Pattern CODE_IN_BOX = Pattern
			.compile("Código de configuração: ([A-Z0-9]{4}-[A-Z0-9]{4})");

	private final String database = "jdbc:h2:mem:setup_" + UUID.randomUUID() + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1";

	@TempDir
	private Path dataDirectory;

	/** SETUP_CODE and APP_DATA_DIR go by those names, as the environment variables would. */
	private ConfigurableApplicationContext start(String setupCode) {
		return new SpringApplicationBuilder(DonorRegistryApplication.class)
				.web(WebApplicationType.NONE)
				.run("--spring.config.location=classpath:/application.properties",
						"--spring.profiles.active=test",
						"--spring.datasource.url=" + database,
						"--APP_DATA_DIR=" + dataDirectory,
						"--SETUP_CODE=" + setupCode);
	}

	private Path codeFile() {
		return dataDirectory.resolve("setup-code.txt");
	}

	private static String codeShownIn(CharSequence log) {
		return CODE_IN_BOX.matcher(log).results().map(match -> match.group(1)).findFirst().orElseThrow();
	}

	private static int occurrences(String log, String text) {
		return log.split(Pattern.quote(text), -1).length - 1;
	}

	private static SetupCodeCheck check(ConfigurableApplicationContext context, String typed) {
		return context.getBean(SetupCodeVerifier.class).check(typed);
	}

	private static void createAdministrator(ConfigurableApplicationContext context) {
		context.getBean(UserAccountRepository.class).saveAndFlush(
				new UserAccountFactory(new PasswordHasher()).newAccount("admin.teste", TestPasswords.next()));
	}

	// F-1
	@Test
	@DisplayName("Dado nenhum administrador e nenhum arquivo, quando sobe, então grava o código, mostra o quadro uma vez e aceita esse código")
	void generatesStoresAndShowsTheCode(CapturedOutput output) throws IOException {
		// Arrange (empty data folder)

		// Act
		try (ConfigurableApplicationContext context = start("")) {

			// Assert
			String shown = codeShownIn(output);
			assertThat(output.getAll()).contains(BOX_TITLE, "Abra o endereço do sistema e informe o código.");
			assertThat(occurrences(output.getAll(), BOX_TITLE)).isEqualTo(1);
			assertThat(occurrences(output.getAll(), shown)).as("the code is logged in the box only").isEqualTo(1);
			assertThat(codeFile()).content(StandardCharsets.UTF_8).isEqualTo(shown + "\n");
			assertThat(check(context, shown)).isEqualTo(new SetupCodeCheck.Accepted());
		}
	}

	// F-1
	@Test
	@DisabledOnOs(OS.WINDOWS)
	@DisplayName("Dado nenhum arquivo, quando sobe, então o arquivo gravado é acessível só pelo dono")
	void storedFileIsForTheOwnerOnly() throws IOException {
		// Arrange (empty data folder)

		// Act
		start("").close();

		// Assert
		assertThat(PosixFilePermissions.toString(Files.getPosixFilePermissions(codeFile()))).isEqualTo("rw-------");
	}

	// F-2
	@Test
	@DisplayName("Dado um arquivo da inicialização anterior, quando reinicia, então reaproveita o mesmo código e mostra o quadro de novo")
	void reusesTheStoredCodeAfterARestart(CapturedOutput output) {
		// Arrange
		start("").close();
		String first = codeShownIn(output);
		int restart = output.getAll().length();

		// Act
		try (ConfigurableApplicationContext context = start("")) {

			// Assert
			String afterRestart = output.getAll().substring(restart);
			assertThat(afterRestart).contains(BOX_TITLE);
			assertThat(codeShownIn(afterRestart)).isEqualTo(first);
			assertThat(check(context, first)).isEqualTo(new SetupCodeCheck.Accepted());
		}
	}

	// F-2
	@Test
	@DisabledOnOs(OS.WINDOWS)
	@DisplayName("Dado um arquivo reaproveitado que ficou aberto para outros, quando sobe, então volta a ser só do dono")
	void restrictsAReusedFile() throws IOException {
		// Arrange
		start("").close();
		Files.setPosixFilePermissions(codeFile(), PosixFilePermissions.fromString("rw-r--r--"));

		// Act
		start("").close();

		// Assert
		assertThat(PosixFilePermissions.toString(Files.getPosixFilePermissions(codeFile()))).isEqualTo("rw-------");
	}

	// F-3
	@Test
	@DisplayName("Dado um arquivo com lixo, quando sobe, então grava um código novo sem mostrar o conteúdo ruim")
	void replacesAnInvalidFile(CapturedOutput output) throws IOException {
		// Arrange
		String garbage = "lixo-" + TestSetupCodes.random(20);
		Files.writeString(codeFile(), garbage);

		// Act
		try (ConfigurableApplicationContext context = start("")) {

			// Assert
			String shown = codeShownIn(output);
			assertThat(output).doesNotContain(garbage);
			assertThat(codeFile()).content(StandardCharsets.UTF_8).isEqualTo(shown + "\n");
			assertThat(check(context, shown)).isEqualTo(new SetupCodeCheck.Accepted());
		}
	}

	static Stream<Arguments> configurationsWithAnAdministrator() {
		return Stream.of(
			Arguments.of(Named.of("sem SETUP_CODE", "")),
			Arguments.of(Named.of("com SETUP_CODE", TestSetupCodes.next()))
		);
	}

	// F-4
	@ParameterizedTest(name = "{0}")
	@MethodSource("configurationsWithAnAdministrator")
	@DisplayName("Dado um administrador e sobras de arquivo, quando sobe, então apaga as sobras, não carrega código e não escreve nada no log")
	void doesNothingButCleanUpWhenThereIsAnAdministrator(String setupCode, CapturedOutput output)
			throws IOException {
		// Arrange
		try (ConfigurableApplicationContext context = start("")) {
			createAdministrator(context);
		}
		String leftover = codeShownIn(output);
		Files.createFile(dataDirectory.resolve("setup-code123.tmp"));
		int restart = output.getAll().length();

		// Act
		try (ConfigurableApplicationContext context = start(setupCode)) {

			// Assert
			assertThat(output.getAll().substring(restart)).doesNotContain(BOX_TITLE, "Código de configuração",
					leftover, "setup code", "setup-code", "SetupCode");
			assertThat(dataDirectory).isEmptyDirectory();
			assertThat(check(context, leftover)).isEqualTo(new SetupCodeCheck.Unavailable());
		}
	}

	// E-1
	@Test
	@DisplayName("Dado um SETUP_CODE válido, quando sobe, então aceita esse código, não o mostra no log e não cria arquivo")
	void usesTheConfiguredCodeWithoutShowingOrStoringIt(CapturedOutput output) {
		// Arrange
		String code = TestSetupCodes.next();

		// Act
		try (ConfigurableApplicationContext context = start(TestSetupCodes.hyphenated(code))) {

			// Assert
			assertThat(output).contains(BOX_TITLE, "o definido em SETUP_CODE (não é mostrado)");
			assertThat(output.getAll().toUpperCase(Locale.ROOT)).doesNotContain(code,
					TestSetupCodes.hyphenated(code));
			assertThat(codeFile()).doesNotExist();
			assertThat(check(context, code)).isEqualTo(new SetupCodeCheck.Accepted());
		}
	}

	// E-3
	@Test
	@DisplayName("Dado um arquivo existente e um SETUP_CODE, quando sobe, então vale o SETUP_CODE e o arquivo é apagado")
	void configuredCodeWinsOverTheStoredOne(CapturedOutput output) {
		// Arrange
		start("").close();
		String stored = codeShownIn(output);
		String configured = TestSetupCodes.differingAt(stored.replace("-", ""), 7);
		int restart = output.getAll().length();

		// Act
		try (ConfigurableApplicationContext context = start(configured)) {

			// Assert
			assertThat(codeFile()).doesNotExist();
			assertThat(output.getAll().substring(restart)).doesNotContain(stored, configured,
					TestSetupCodes.hyphenated(configured));
			assertThat(check(context, stored)).isEqualTo(new SetupCodeCheck.Rejected(4));
			assertThat(check(context, configured)).isEqualTo(new SetupCodeCheck.Accepted());
		}
	}

	static Stream<Arguments> invalidSetupCodes() {
		String code = TestSetupCodes.next();
		String marker = TestSetupCodes.random(12);
		return Stream.of(
			invalid("curto", code.substring(0, 7), code.substring(0, 7)),
			invalid("longo", code + "A", code),
			invalid("com caractere ambíguo", code.substring(0, 7) + "0", code.substring(0, 7)),
			invalid("só espaços", "        ", null),
			invalid("com ${...}", "${" + marker + "}", marker)
		);
	}

	// E-2
	@ParameterizedTest(name = "{0}")
	@MethodSource("invalidSetupCodes")
	@DisplayName("Dado um SETUP_CODE inválido, quando sobe, então a aplicação não sobe e o valor não aparece em mensagem nem log")
	void doesNotStartWithAnInvalidConfiguredCode(String value, String mustNotAppear, CapturedOutput output) {
		// Arrange (the value comes from the source)

		// Act
		Throwable thrown = catchThrowable(() -> start(value).close());

		// Assert
		assertThat(thrown).hasRootCauseInstanceOf(InvalidSetupCodeException.class);
		assertThat(output).contains("SETUP_CODE inválido").doesNotContain(BOX_TITLE);
		assertThat(codeFile()).doesNotExist();
		if (mustNotAppear != null) {
			assertThat(output).doesNotContain(mustNotAppear);
			assertThat(messagesOf(thrown)).allSatisfy(message -> assertThat(message).doesNotContain(mustNotAppear));
		}
	}

	@Test
	@DisplayName("Dado um administrador e um SETUP_CODE inválido, quando sobe, então a aplicação também não sobe")
	void invalidConfiguredCodeStopsASystemThatHasAnAdministrator() {
		// Arrange
		try (ConfigurableApplicationContext context = start("")) {
			createAdministrator(context);
		}

		// Act
		Throwable thrown = catchThrowable(() -> start(TestSetupCodes.random(7)).close());

		// Assert
		assertThat(thrown).hasRootCauseInstanceOf(InvalidSetupCodeException.class);
	}

	@Test
	@DisplayName("Dado nenhum administrador e uma pasta no lugar do arquivo, quando sobe, então a aplicação não sobe")
	void doesNotStartWhenTheFileCannotBeUsed(CapturedOutput output) throws IOException {
		// Arrange
		Files.createDirectory(codeFile());

		// Act
		Throwable thrown = catchThrowable(() -> start("").close());

		// Assert
		assertThat(causesOf(thrown)).anyMatch(SetupCodeStorageException.class::isInstance);
		assertThat(output).doesNotContain(BOX_TITLE);
	}

	@Test
	@DisplayName("Dado um administrador e uma sobra que não dá para apagar, quando sobe, então avisa no log e sobe assim mesmo")
	void startsAndWarnsWhenTheLeftoverCannotBeDeleted(CapturedOutput output) throws IOException {
		// Arrange: a directory with something inside cannot be deleted as a file
		try (ConfigurableApplicationContext context = start(TestSetupCodes.next())) {
			createAdministrator(context);
		}
		Files.createDirectory(codeFile());
		Files.createFile(codeFile().resolve("ocupado"));

		// Act
		try (ConfigurableApplicationContext context = start("")) {

			// Assert
			assertThat(context.isRunning()).isTrue();
			assertThat(output).contains("Could not delete the leftover setup code file", codeFile().toString());
		}
	}

	private static List<Throwable> causesOf(Throwable thrown) {
		return Stream.iterate(thrown, cause -> cause != null, Throwable::getCause).toList();
	}

	private static List<String> messagesOf(Throwable thrown) {
		return causesOf(thrown).stream().map(cause -> String.valueOf(cause.getMessage())).toList();
	}

	private static Arguments invalid(String name, String value, String mustNotAppear) {
		return Arguments.of(Named.of(name, value), mustNotAppear);
	}
}
