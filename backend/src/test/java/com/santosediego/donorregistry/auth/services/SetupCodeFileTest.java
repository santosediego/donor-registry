package com.santosediego.donorregistry.auth.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import com.santosediego.donorregistry.auth.services.exceptions.SetupCodeStorageException;
import com.santosediego.donorregistry.support.TestSetupCodes;

/** Every test has its own temporary folder, deleted by JUnit. */
@ExtendWith(OutputCaptureExtension.class)
class SetupCodeFileTest {

	@TempDir
	private Path temporaryFolder;

	private final String value = TestSetupCodes.next();
	private final SetupCode code = SetupCode.parse(value).orElseThrow();

	private Path dataDirectory() {
		return temporaryFolder.resolve("data");
	}

	private Path path() {
		return dataDirectory().resolve("setup-code.txt");
	}

	private SetupCodeFile file() {
		return new SetupCodeFile(dataDirectory());
	}

	private void existingContent(byte[] content) throws IOException {
		Files.createDirectories(dataDirectory());
		Files.write(path(), content);
	}

	private static List<String> namesIn(Path directory) throws IOException {
		try (Stream<Path> files = Files.list(directory)) {
			return files.map(file -> file.getFileName().toString()).sorted().toList();
		}
	}

	private static String permissionsOf(Path path) throws IOException {
		return PosixFilePermissions.toString(Files.getPosixFilePermissions(path));
	}

	// F-5
	@Test
	@DisplayName("Dado nenhuma pasta de dados, quando grava o código, então o arquivo tem só o código e uma quebra de linha, sem sobras")
	void writesOnlyTheCode() throws IOException {
		// Arrange
		SetupCodeFile file = file();

		// Act
		file.write(code);

		// Assert
		assertThat(path()).content(StandardCharsets.UTF_8).isEqualTo(TestSetupCodes.hyphenated(value) + "\n");
		assertThat(namesIn(dataDirectory())).containsExactly("setup-code.txt");
	}

	// F-1
	@Test
	@DisabledOnOs(OS.WINDOWS)
	@DisplayName("Dado nenhuma pasta de dados, quando grava o código, então só o dono acessa o arquivo (600) e a pasta criada (700)")
	void restrictsTheFileAndTheNewDirectoryToTheOwner() throws IOException {
		// Arrange
		SetupCodeFile file = file();

		// Act
		file.write(code);

		// Assert
		assertThat(permissionsOf(path())).isEqualTo("rw-------");
		assertThat(permissionsOf(dataDirectory())).isEqualTo("rwx------");
	}

	@Test
	@DisabledOnOs(OS.WINDOWS)
	@DisplayName("Dado uma pasta de dados que já existe, quando grava o código, então não muda as permissões dela")
	void keepsThePermissionsOfAnExistingDirectory() throws IOException {
		// Arrange
		Files.createDirectory(dataDirectory());
		Files.setPosixFilePermissions(dataDirectory(), PosixFilePermissions.fromString("rwxr-x---"));

		// Act
		file().write(code);

		// Assert
		assertThat(permissionsOf(dataDirectory())).isEqualTo("rwxr-x---");
	}

	// A different file key means a new file was renamed over the old one, not rewritten in place
	@Test
	@DisabledOnOs(OS.WINDOWS)
	@DisplayName("Dado um arquivo existente, quando grava outro código, então troca o arquivo inteiro em vez de reescrever o conteúdo")
	void replacesTheFileInsteadOfRewritingIt() throws IOException {
		// Arrange
		existingContent("antigo".getBytes(StandardCharsets.US_ASCII));
		Object oldKey = Files.readAttributes(path(), BasicFileAttributes.class).fileKey();

		// Act
		file().write(code);

		// Assert
		assertThat(Files.readAttributes(path(), BasicFileAttributes.class).fileKey()).isNotEqualTo(oldKey);
		assertThat(path()).content(StandardCharsets.UTF_8).isEqualTo(TestSetupCodes.hyphenated(value) + "\n");
		assertThat(namesIn(dataDirectory())).containsExactly("setup-code.txt");
	}

	@Test
	@DisplayName("Dado um código gravado, quando lê, então devolve o mesmo código")
	void readsBackWhatItWrote() {
		// Arrange
		file().write(code);

		// Act
		Optional<SetupCode> read = file().read();

		// Assert
		assertThat(read).hasValueSatisfying(
				stored -> assertThat(stored.formatted()).isEqualTo(TestSetupCodes.hyphenated(value)));
	}

	@Test
	@DisplayName("Dado nenhum arquivo, quando lê, então devolve vazio sem avisar nada e sem criar nada")
	void readsNothingWhenThereIsNoFile(CapturedOutput output) {
		// Arrange
		SetupCodeFile file = file();

		// Act
		Optional<SetupCode> read = file.read();

		// Assert
		assertThat(read).isEmpty();
		assertThat(dataDirectory()).doesNotExist();
		assertThat(output).doesNotContain("setup-code");
	}

	static Stream<Arguments> invalidContents() {
		String marker = TestSetupCodes.next();
		String hyphenated = TestSetupCodes.hyphenated(marker);
		String start = marker.substring(0, 4);
		return Stream.of(
			content("vazio", "", marker),
			content("lixo", "isto não é um código " + marker, marker),
			content("truncado", hyphenated.substring(0, 7), hyphenated.substring(0, 7)),
			content("dois códigos", hyphenated + "\n" + hyphenated + "\n", start),
			content("código e um nome de usuário", hyphenated + "\nadmin.teste\n", start),
			content("grande demais", hyphenated + " ".repeat(100), start),
			content("bytes binários", "\u0000\u0001ÿ" + start, start)
		);
	}

	// F-3
	@ParameterizedTest(name = "{0}")
	@MethodSource("invalidContents")
	@DisplayName("Dado um arquivo com conteúdo inválido, quando lê, então devolve vazio e avisa sem mostrar o conteúdo")
	void treatsInvalidContentAsMissing(String content, String mustNotAppear, CapturedOutput output) throws IOException {
		// Arrange
		existingContent(content.getBytes(StandardCharsets.UTF_8));

		// Act
		Optional<SetupCode> read = file().read();

		// Assert
		assertThat(read).isEmpty();
		assertThat(output).contains("Invalid content in", path().toString()).doesNotContain(mustNotAppear)
				.doesNotContain("admin.teste");
	}

	@Test
	@DisabledOnOs(OS.WINDOWS)
	@DisplayName("Dado um arquivo aberto para outros, quando restringe, então volta a ser só do dono")
	void restrictsAnOpenFileToTheOwner() throws IOException {
		// Arrange
		file().write(code);
		Files.setPosixFilePermissions(path(), PosixFilePermissions.fromString("rw-r--r--"));

		// Act
		file().restrictToOwner();

		// Assert
		assertThat(permissionsOf(path())).isEqualTo("rw-------");
	}

	@Test
	@DisplayName("Dado o arquivo e uma sobra de escrita interrompida, quando apaga, então some só o que é do código")
	void deletesTheFileAndLeftoversOnly() throws IOException {
		// Arrange
		file().write(code);
		Files.createFile(dataDirectory().resolve("setup-code123.tmp"));
		Files.createFile(dataDirectory().resolve("outro-arquivo.txt"));

		// Act
		file().delete();

		// Assert
		assertThat(namesIn(dataDirectory())).containsExactly("outro-arquivo.txt");
	}

	@Test
	@DisplayName("Dado nenhuma pasta de dados, quando apaga, então não falha nem cria nada")
	void deletingNothingIsFine() {
		// Arrange
		SetupCodeFile file = file();

		// Act and Assert
		assertThatCode(file::delete).doesNotThrowAnyException();
		assertThat(dataDirectory()).doesNotExist();
	}

	@Test
	@DisplayName("Dado um arquivo comum no lugar da pasta de dados, quando grava, então falha informando o caminho e sem o código")
	void failsToWriteWithoutShowingTheCode() throws IOException {
		// Arrange
		Files.createFile(dataDirectory());

		// Act
		Throwable thrown = catchThrowable(() -> file().write(code));

		// Assert
		assertThat(thrown).isInstanceOf(SetupCodeStorageException.class).hasMessageContaining(path().toString());
		for (Throwable cause = thrown; cause != null; cause = cause.getCause()) {
			assertThat(String.valueOf(cause.getMessage())).doesNotContain(value)
					.doesNotContain(TestSetupCodes.hyphenated(value));
		}
	}

	@Test
	@DisplayName("Dado uma pasta no lugar do arquivo, quando lê, então falha em vez de considerar que não há arquivo")
	void failsToReadWhatIsNotAFile() throws IOException {
		// Arrange
		Files.createDirectories(path());

		// Act
		Throwable thrown = catchThrowable(() -> file().read());

		// Assert
		assertThat(thrown).isInstanceOf(SetupCodeStorageException.class);
	}

	@Test
	@DisplayName("Dado uma gravação que falha na troca do arquivo, quando termina, então não deixa o temporário com o código")
	void leavesNoTemporaryFileWhenTheWriteFails() throws IOException {
		// Arrange: a directory with something inside cannot be replaced by a file
		Files.createDirectories(path());
		Files.createFile(path().resolve("ocupado"));

		// Act
		Throwable thrown = catchThrowable(() -> file().write(code));

		// Assert
		assertThat(thrown).isInstanceOf(SetupCodeStorageException.class);
		assertThat(namesIn(dataDirectory())).containsExactly("setup-code.txt");
	}

	// A zip file system has no POSIX permissions, like Windows
	@Test
	@DisplayName("Dado um sistema de arquivos sem permissões POSIX, quando grava e regrava, então funciona e avisa sem mostrar o código")
	void writesAndWarnsWithoutPosixPermissions(CapturedOutput output) throws IOException {
		// Arrange
		URI zip = URI.create("jar:" + temporaryFolder.resolve("no-posix.zip").toUri());
		try (FileSystem fileSystem = FileSystems.newFileSystem(zip, Map.of("create", "true"))) {
			Path directory = fileSystem.getPath("/data");
			SetupCodeFile file = new SetupCodeFile(directory);

			// Act
			file.write(code);
			file.write(code);
			file.restrictToOwner();

			// Assert
			assertThat(file.read()).isPresent();
			assertThat(namesIn(directory)).containsExactly("setup-code.txt");
		}
		assertThat(output).contains("Cannot restrict the permissions of").doesNotContain(value)
				.doesNotContain(TestSetupCodes.hyphenated(value));
	}

	private static Arguments content(String name, String content, String mustNotAppear) {
		return Arguments.of(Named.of(name, content), mustNotAppear);
	}
}
