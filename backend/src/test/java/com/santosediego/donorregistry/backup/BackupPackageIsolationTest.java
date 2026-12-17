package com.santosediego.donorregistry.backup;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Reads the source files: nothing outside the backup package may refer to it. */
class BackupPackageIsolationTest {

	private static final Path MAIN_SOURCES = Path.of("src/main/java/com/santosediego/donorregistry");
	private static final Path BACKUP_SOURCES = MAIN_SOURCES.resolve("backup");
	private static final String BACKUP_PACKAGE = "com.santosediego.donorregistry.backup";

	@Test
	@DisplayName("B-10: Dado o código do projeto fora do pacote backup, quando procura referências a ele, então nenhuma existe")
	void nothingOutsideBackupRefersToIt() throws IOException {
		// Arrange
		List<Path> sources;
		try (Stream<Path> files = Files.walk(MAIN_SOURCES)) {
			sources = files.filter(file -> file.toString().endsWith(".java")).toList();
		}
		List<String> violations = new ArrayList<>();

		// Act
		for (Path source : sources) {
			if (!source.startsWith(BACKUP_SOURCES) && Files.readString(source).contains(BACKUP_PACKAGE)) {
				violations.add(source.getFileName().toString());
			}
		}

		// Assert
		assertThat(Files.isDirectory(BACKUP_SOURCES)).as("the backup package exists").isTrue();
		// Control: the name searched for is the real one (a typo in it would make the search find nothing)
		assertThat(Files.readString(BACKUP_SOURCES.resolve("resources/BackupResource.java")))
				.as("the package name searched for is the one the package declares").contains(BACKUP_PACKAGE + ".resources;");
		assertThat(sources).as("source files found in %s", MAIN_SOURCES).hasSizeGreaterThan(50);
		assertThat(violations).isEmpty();
	}
}
