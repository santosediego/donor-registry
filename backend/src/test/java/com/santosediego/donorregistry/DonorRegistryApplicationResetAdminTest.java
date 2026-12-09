package com.santosediego.donorregistry;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.santosediego.donorregistry.support.FakeAdminTerminal;

/** The entry point of the command: the exit code is returned, never System.exit, so these tests can run it. */
class DonorRegistryApplicationResetAdminTest {

	@Test
	@DisplayName("Dado um argumento além de reset-admin, quando o comando é chamado, então recusa sem iniciar a aplicação nem pedir senha")
	void refusesAnyExtraArgument() {
		// Arrange
		ByteArrayOutputStream errors = new ByteArrayOutputStream();
		FakeAdminTerminal terminal = new FakeAdminTerminal(true, "x", "x");

		// Act
		int exit = DonorRegistryApplication.runResetAdmin(new String[] { "reset-admin", "--password=x" }, terminal,
				new PrintStream(errors, true, StandardCharsets.UTF_8));

		// Assert
		assertThat(exit).isEqualTo(1);
		assertThat(terminal.prompts()).isEmpty();
		assertThat(errors.toString(StandardCharsets.UTF_8)).contains("sem outros argumentos");
	}

	@Test
	@DisplayName("Dado um banco sem administrador, quando o comando roda de verdade, então recusa e não deixa setup-code.txt")
	void leavesNoSetupCodeBehind(@TempDir Path dataDirectory) throws Exception {
		// Arrange
		FakeAdminTerminal terminal = new FakeAdminTerminal(true, "x", "x");
		String database = "--spring.datasource.url=jdbc:h2:mem:reset_" + UUID.randomUUID() + ";MODE=PostgreSQL";

		// Act
		int exit = DonorRegistryApplication.runResetAdmin(new String[] { "reset-admin" }, terminal, System.err,
				"--spring.profiles.active=test", database, "--app.data-dir=" + dataDirectory);

		// Assert
		assertThat(exit).isEqualTo(1);
		assertThat(terminal.shownText()).contains("Não há administrador");
		try (Stream<Path> files = Files.list(dataDirectory)) {
			assertThat(files).isEmpty();
		}
	}
}
