package com.santosediego.donorregistry.auth.services;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SetupCodeGeneratorTest {

	// The agreed alphabet, written here and not read from the application: no 0, O, 1, I or L
	private static final String FORMAT = "[ABCDEFGHJKMNPQRSTUVWXYZ23456789]{4}-[ABCDEFGHJKMNPQRSTUVWXYZ23456789]{4}";

	private final SetupCodeGenerator generator = new SetupCodeGenerator();

	// C-1
	@Test
	@DisplayName("Dado milhares de gerações, quando gera o código, então todos têm o formato XXXX-XXXX sem caracteres ambíguos")
	void generatesCodesInTheAgreedFormat() {
		// Arrange
		int generations = 10_000;

		// Act
		List<String> codes = Stream.generate(() -> generator.next().formatted()).limit(generations).toList();

		// Assert
		assertThat(codes).hasSize(generations).allSatisfy(code -> assertThat(code).matches(FORMAT));
	}

	// C-2. A sanity check only: two different codes do not prove that the generator is random
	@Test
	@DisplayName("Dado um código gerado, quando gera outro, então eles são diferentes")
	void generatesDifferentCodes() {
		// Arrange
		String first = generator.next().formatted();

		// Act
		String second = generator.next().formatted();

		// Assert
		assertThat(second).isNotEqualTo(first);
	}
}
