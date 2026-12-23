package com.santosediego.donorregistry.donor;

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

/** Reads the source files: the donor package must not use auth, backup, settings or report. */
class DonorPackageIndependenceTest {

	private static final Path DONOR_SOURCES = Path.of("src/main/java/com/santosediego/donorregistry/donor");

	// A reference (import or full name) to one of the other feature packages
	private static final Pattern OTHER_FEATURE = Pattern
			.compile("com\\.santosediego\\.donorregistry\\.(auth|backup|settings|report)\\b[\\w.*]*");

	@Test
	@DisplayName("Dado o código do pacote donor, quando procura referências ao projeto, então nenhuma aponta para auth, backup, settings ou report")
	void donorDoesNotDependOnTheOtherFeatures() throws IOException {
		// Arrange
		List<Path> sources;
		try (Stream<Path> files = Files.walk(DONOR_SOURCES)) {
			sources = files.filter(file -> file.toString().endsWith(".java")).toList();
		}
		List<String> violations = new ArrayList<>();

		// Act
		for (Path source : sources) {
			Matcher matcher = OTHER_FEATURE.matcher(Files.readString(source));
			while (matcher.find()) {
				violations.add(source.getFileName() + " -> " + matcher.group());
			}
		}

		// Assert
		assertThat(sources).as("source files found in %s", DONOR_SOURCES).isNotEmpty();
		assertThat(violations).isEmpty();
	}
}
