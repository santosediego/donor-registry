package com.santosediego.donorregistry.settings;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Reads the source files: the settings package must not use anything else from this project. */
class SettingsPackageIndependenceTest {

	private static final Path SETTINGS_SOURCES = Path.of("src/main/java/com/santosediego/donorregistry/settings");

	// Any project reference (import or full name) that does not continue with "settings"
	private static final Pattern OUTSIDE_SETTINGS = Pattern
			.compile("com\\.santosediego\\.donorregistry\\.(?!settings\\b)[\\w.*]+");

	@Test
	@DisplayName("E-10: Dado o código do pacote settings, quando procura referências ao projeto, então nenhuma aponta para fora de settings")
	void settingsDoesNotDependOnTheRestOfTheProject() throws IOException {
		// Arrange
		List<Path> sources;
		try (Stream<Path> files = Files.walk(SETTINGS_SOURCES)) {
			sources = files.filter(file -> file.toString().endsWith(".java")).toList();
		}
		List<String> violations = new ArrayList<>();

		// Act
		for (Path source : sources) {
			Matcher matcher = OUTSIDE_SETTINGS.matcher(Files.readString(source));
			while (matcher.find()) {
				violations.add(source.getFileName() + " -> " + matcher.group());
			}
		}

		// Assert
		assertThat(sources).as("source files found in %s", SETTINGS_SOURCES).isNotEmpty();
		assertThat(violations).isEmpty();
	}
}
