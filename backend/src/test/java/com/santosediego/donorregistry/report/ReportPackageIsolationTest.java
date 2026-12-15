package com.santosediego.donorregistry.report;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Reads the source files: nothing outside the report package may refer to it. */
class ReportPackageIsolationTest {

	private static final Path MAIN_SOURCES = Path.of("src/main/java/com/santosediego/donorregistry");
	private static final Path REPORT_SOURCES = MAIN_SOURCES.resolve("report");
	private static final String REPORT_PACKAGE = "com.santosediego.donorregistry.report";

	@Test
	@DisplayName("R-11: Dado o código do projeto fora do pacote report, quando procura referências a ele, então nenhuma existe")
	void nothingOutsideReportRefersToIt() throws IOException {
		// Arrange
		List<Path> sources;
		try (Stream<Path> files = Files.walk(MAIN_SOURCES)) {
			sources = files.filter(file -> file.toString().endsWith(".java")).toList();
		}
		List<String> violations = new ArrayList<>();

		// Act
		for (Path source : sources) {
			if (!source.startsWith(REPORT_SOURCES) && Files.readString(source).contains(REPORT_PACKAGE)) {
				violations.add(source.getFileName().toString());
			}
		}

		// Assert
		assertThat(Files.isDirectory(REPORT_SOURCES)).as("the report package exists").isTrue();
		assertThat(sources).as("source files found in %s", MAIN_SOURCES).hasSizeGreaterThan(50);
		assertThat(violations).isEmpty();
	}
}
