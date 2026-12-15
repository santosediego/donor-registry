package com.santosediego.donorregistry.auth.services;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** The recovery code: format, generator and normalization of what is typed. */
class RecoveryCodeTest {

	// The agreed alphabet, written here and not read from the application: Crockford, no I, L, O or U
	private static final String GROUP = "[0123456789ABCDEFGHJKMNPQRSTVWXYZ]{4}";
	private static final String FORMAT = GROUP + "-" + GROUP + "-" + GROUP + "-" + GROUP;

	private final RecoveryCodeGenerator generator = new RecoveryCodeGenerator();

	@Test
	@DisplayName("K-1: Dado milhares de gerações, quando gera o código, então todos têm 16 caracteres do alfabeto Crockford em 4 grupos, e dois seguidos diferem")
	void generatesCodesInTheAgreedFormat() {
		// Arrange
		int generations = 10_000;

		// Act
		List<RecoveryCode> codes = Stream.generate(generator::next).limit(generations).toList();

		// Assert
		assertThat(codes).allSatisfy(code -> {
			assertThat(code.formatted()).matches(FORMAT);
			assertThat(code.secret()).isEqualTo(code.formatted().replace("-", ""));
		});
		assertThat(codes.get(1).secret()).isNotEqualTo(codes.get(0).secret());
	}

	@ParameterizedTest(name = "[{index}] \"{0}\"")
	@ValueSource(strings = { "K7QM-0XD2-1TWP-HN1R", "k7qm-0xd2-1twp-hn1r", "K7QM 0XD2 1TWP HN1R", "k7qm0xd21twphn1r",
			"  K7QM-0XD2 1twp\tHN1R  ", "K7QM-OXD2-ITWP-HNLR", "k7qm oxd2 itwp hnlr", "K7QM\u00A00XD2-1TWP-HN1R" })
	@DisplayName("K-2: Dado o mesmo código em minúsculas, com hífen, espaço, tudo junto ou com O/I/L, quando lê, então dá o mesmo código")
	void readsEveryAcceptedSpellingAsTheSameCode(String typed) {
		// Arrange
		String expected = "K7QM0XD21TWPHN1R";

		// Act
		Optional<RecoveryCode> code = RecoveryCode.parse(typed);

		// Assert
		assertThat(code).map(RecoveryCode::secret).contains(expected);
	}

	@ParameterizedTest(name = "[{index}] \"{0}\"")
	@NullAndEmptySource
	@ValueSource(strings = { " - ", "K7QM-0XD2-1TWP-HN1", "K7QM-0XD2-1TWP-HN1R2", "K7QM-0XD2-1TWP-HNUR",
			"K7QM-0XD2-1TWP-HNÁR", "K7QM-0XD2-1TWP-HN*R", "K7QM-0XD2-1TWP-HNſR", "K7QM-0XD2-1TWP-HN1R_",
			"K7QM-0XD2-1TWP-HN1R                                                 " })
	@DisplayName("K-2: Dado um texto que não pode ser um código (tamanho, U, acento, símbolo, longo demais), quando lê, então recusa")
	void refusesImpossibleCodes(String typed) {
		// Act
		Optional<RecoveryCode> code = RecoveryCode.parse(typed);

		// Assert
		assertThat(code).isEmpty();
	}

	@Test
	@DisplayName("K-3: Dado um código, quando vira texto, então não mostra o código")
	void toStringHidesTheCode() {
		// Arrange
		RecoveryCode code = generator.next();

		// Act
		String text = code.toString();

		// Assert
		assertThat(text).isEqualTo("RecoveryCode[hidden]").doesNotContain(code.secret())
				.doesNotContain(code.formatted());
	}
}
