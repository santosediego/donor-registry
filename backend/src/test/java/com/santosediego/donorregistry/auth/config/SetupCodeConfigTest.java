package com.santosediego.donorregistry.auth.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.santosediego.donorregistry.auth.services.SetupCodeFile;

class SetupCodeConfigTest {

	@ParameterizedTest(name = "[{0}]")
	@ValueSource(strings = { "", "   " })
	@DisplayName("Dado APP_DATA_DIR vazio, quando monta o arquivo, então usa a pasta data e não a pasta de onde a aplicação roda")
	void blankDataDirectoryMeansTheDefaultOne(String value) {
		// Arrange
		SetupCodeConfig config = new SetupCodeConfig();

		// Act
		SetupCodeFile file = config.setupCodeFile(value);

		// Assert
		assertThat(file.path()).isEqualTo(Path.of("data", "setup-code.txt"));
	}
}
