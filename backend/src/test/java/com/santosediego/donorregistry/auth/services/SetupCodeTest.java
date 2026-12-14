package com.santosediego.donorregistry.auth.services;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Locale;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.santosediego.donorregistry.support.TestSetupCodes;

class SetupCodeTest {

	private static final String CODE = TestSetupCodes.next();

	private static SetupCode parsed(String text) {
		return SetupCode.parse(text).orElseThrow();
	}

	private static String lower(String text) {
		return text.toLowerCase(Locale.ROOT);
	}

	// Spaces between every character, and around
	private static String spacedOut(String text) {
		return "  " + String.join(" ", text.split("")) + "  ";
	}

	static Stream<Arguments> sameCodeTypedInOtherWays() {
		String hyphenated = TestSetupCodes.hyphenated(CODE);
		return Stream.of(
			typed("igual", CODE),
			typed("com hífen", hyphenated),
			typed("minúsculas com hífen", lower(hyphenated)),
			typed("minúsculas sem hífen", lower(CODE)),
			typed("espaços em volta e no meio", spacedOut(lower(hyphenated))),
			typed("tabulação e quebra de linha", "\t" + hyphenated + "\r\n"),
			typed("espaço não separável", CODE.substring(0, 4) + "\u00A0" + CODE.substring(4))
		);
	}

	// C-3
	@ParameterizedTest(name = "{0}")
	@MethodSource("sameCodeTypedInOtherWays")
	@DisplayName("Dado o código certo escrito de outro jeito, quando compara, então aceita (ignora caixa, hífen e espaço)")
	void ignoresCaseHyphensAndSpaces(String typed) {
		// Arrange
		SetupCode code = parsed(CODE);

		// Act
		boolean matches = code.matches(typed);

		// Assert
		assertThat(matches).isTrue();
	}

	// C-3
	@ParameterizedTest(name = "posição {0}")
	@MethodSource("positions")
	@DisplayName("Dado um código com um único caractere diferente, quando compara, então recusa")
	void rejectsASingleDifferentCharacter(int position) {
		// Arrange
		SetupCode code = parsed(CODE);
		String typed = TestSetupCodes.differingAt(CODE, position);

		// Act
		boolean matches = code.matches(typed);

		// Assert
		assertThat(matches).isFalse();
	}

	static IntStream positions() {
		return IntStream.range(0, 8);
	}

	static Stream<Arguments> wrongSizeOrMissing() {
		return Stream.of(
			typed("um caractere a menos", CODE.substring(0, 7)),
			typed("um caractere a mais", CODE + "A"),
			typed("duas vezes o código", CODE + CODE),
			typed("vazio", ""),
			typed("só espaços e hífens", "  -  -  "),
			typed("nulo", null)
		);
	}

	// C-3
	@ParameterizedTest(name = "{0}")
	@MethodSource("wrongSizeOrMissing")
	@DisplayName("Dado um texto de outro tamanho, vazio ou nulo, quando compara, então recusa")
	void rejectsOtherSizesAndMissingText(String typed) {
		// Arrange
		SetupCode code = parsed(CODE);

		// Act
		boolean matches = code.matches(typed);

		// Assert
		assertThat(matches).isFalse();
	}

	static Stream<Arguments> strangeInput() {
		String rest = CODE.substring(1);
		return Stream.of(
			typed("letra acentuada", "Á" + rest),
			typed("emoji no lugar de um caractere", "😀" + rest),
			typed("código seguido de emoji", CODE + "😀"),
			typed("10 mil caracteres", "A".repeat(10_000)),
			typed("código com 10 mil espaços", CODE + " ".repeat(10_000)),
			typed("caractere nulo", CODE + "\u0000"),
			typed("caractere de controle no meio", CODE.substring(0, 4) + "\u0007" + CODE.substring(4)),
			typed("sublinhado no lugar do hífen", CODE.substring(0, 4) + "_" + CODE.substring(4)),
			typed("travessão no lugar do hífen", CODE.substring(0, 4) + "–" + CODE.substring(4))
		);
	}

	// C-4
	@ParameterizedTest(name = "{0}")
	@MethodSource("strangeInput")
	@DisplayName("Dado uma entrada estranha, quando compara, então recusa sem lançar exceção")
	void rejectsStrangeInputWithoutFailing(String typed) {
		// Arrange
		SetupCode code = parsed(CODE);

		// Act
		boolean matches = code.matches(typed);

		// Assert
		assertThat(matches).isFalse();
	}

	static Stream<Arguments> charactersThatBecomeAsciiInUppercase() {
		String six = TestSetupCodes.random(6);
		String seven = TestSetupCodes.random(7);
		return Stream.of(
			Arguments.of(Named.of("s longo (vira S)", "S" + seven), "ſ" + seven),
			Arguments.of(Named.of("ligadura ff (vira FF)", "FF" + six), "ﬀ" + six)
		);
	}

	// C-4
	@ParameterizedTest(name = "{0}")
	@MethodSource("charactersThatBecomeAsciiInUppercase")
	@DisplayName("Dado um caractere de fora do ASCII que vira letra do código em maiúscula, quando compara, então recusa")
	void rejectsLookalikesCreatedByUppercase(String value, String typed) {
		// Arrange
		SetupCode code = parsed(value);

		// Act
		boolean matches = code.matches(typed);

		// Assert
		assertThat(matches).isFalse();
	}

	static Stream<Arguments> malformedCodes() {
		String seven = CODE.substring(0, 7);
		return Stream.of(
			typed("zero", seven + "0"),
			typed("letra O", seven + "O"),
			typed("um", seven + "1"),
			typed("letra I", seven + "I"),
			typed("letra L", seven + "L"),
			typed("letra l minúscula", seven + "l"),
			typed("curto", seven),
			typed("longo", CODE + "A"),
			typed("só espaços", "        "),
			typed("vazio", ""),
			typed("nulo", null)
		);
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("malformedCodes")
	@DisplayName("Dado um texto fora do formato ou com caractere ambíguo, quando interpreta como código, então não aceita")
	void doesNotParseMalformedCodes(String text) {
		// Arrange (the text comes from the source)

		// Act
		Optional<SetupCode> code = SetupCode.parse(text);

		// Assert
		assertThat(code).isEmpty();
	}

	@Test
	@DisplayName("Dado um código escrito em minúsculas e sem hífen, quando interpreta e exibe, então sai no formato XXXX-XXXX")
	void formatsWithTheHyphenForDisplay() {
		// Arrange
		SetupCode code = parsed(lower(CODE));

		// Act
		String formatted = code.formatted();

		// Assert
		assertThat(formatted).isEqualTo(TestSetupCodes.hyphenated(CODE));
	}

	@Test
	@DisplayName("Dado um código, quando vira texto (toString), então o valor não aparece")
	void toStringNeverShowsTheValue() {
		// Arrange
		SetupCode code = parsed(CODE);

		// Act
		String text = code.toString();

		// Assert
		assertThat(text).doesNotContain(CODE).doesNotContain(CODE.substring(0, 4)).doesNotContain(CODE.substring(4));
	}

	private static Arguments typed(String name, String value) {
		return Arguments.of(Named.of(name, value));
	}
}
