package com.santosediego.donorregistry.auth.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.Locale;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;

import com.santosediego.donorregistry.auth.services.exceptions.InvalidSetupCodeException;
import com.santosediego.donorregistry.support.TestSetupCodes;

class ConfiguredSetupCodeTest {

	private static final String MESSAGE = "SETUP_CODE inválido: use 8 caracteres no formato XXXX-XXXX, "
			+ "sem 0, O, 1, I ou L.";

	@ParameterizedTest(name = "[{0}]")
	@NullAndEmptySource
	@DisplayName("Dado SETUP_CODE ausente ou vazio, quando lê, então considera não definido")
	void treatsMissingOrEmptyAsNotSet(String value) {
		// Arrange (the value comes from the source)

		// Act
		ConfiguredSetupCode configured = ConfiguredSetupCode.from(value);

		// Assert
		assertThat(configured.code()).isEmpty();
	}

	@Test
	@DisplayName("Dado SETUP_CODE em minúsculas e sem hífen, quando lê, então aceita o código")
	void acceptsLowercaseWithoutHyphen() {
		// Arrange
		String code = TestSetupCodes.next();

		// Act
		ConfiguredSetupCode configured = ConfiguredSetupCode.from(code.toLowerCase(Locale.ROOT));

		// Assert
		assertThat(configured.code()).hasValueSatisfying(
				value -> assertThat(value.formatted()).isEqualTo(TestSetupCodes.hyphenated(code)));
	}

	static Stream<Arguments> invalidValues() {
		String code = TestSetupCodes.next();
		return Stream.of(
			invalid("curto", code.substring(0, 7)),
			invalid("longo", code + "A"),
			invalid("com zero", code.substring(0, 7) + "0"),
			invalid("com a letra O", code.substring(0, 7) + "O"),
			invalid("só um espaço", " "),
			invalid("só espaços e tabulação", "  \t  "),
			invalid("com comentário no fim", code + " # x")
		);
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("invalidValues")
	@DisplayName("Dado SETUP_CODE inválido, quando lê, então recusa com uma mensagem fixa, sem o valor e sem causa")
	void refusesInvalidValuesWithoutRepeatingThem(String value) {
		// Arrange (the value comes from the source)

		// Act
		Throwable thrown = catchThrowable(() -> ConfiguredSetupCode.from(value));

		// Assert
		assertThat(thrown).isInstanceOf(InvalidSetupCodeException.class).hasMessage(MESSAGE).hasNoCause();
	}

	private static Arguments invalid(String name, String value) {
		return Arguments.of(Named.of(name, value));
	}
}
