package com.santosediego.donorregistry.donor.entities.enums;

import static java.util.Map.entry;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.santosediego.donorregistry.donor.services.exceptions.InvalidEnumValueException;

class StateTest {

	// The 26 states and the Federal District, written by hand on purpose: the test does not ask the enum
	// what the list is. Map.ofEntries refuses a repeated code.
	private static final Map<String, String> UFS = Map.ofEntries(
			entry("AC", "Acre"),
			entry("AL", "Alagoas"),
			entry("AM", "Amazonas"),
			entry("AP", "Amapá"),
			entry("BA", "Bahia"),
			entry("CE", "Ceará"),
			entry("DF", "Distrito Federal"),
			entry("ES", "Espírito Santo"),
			entry("GO", "Goiás"),
			entry("MA", "Maranhão"),
			entry("MG", "Minas Gerais"),
			entry("MS", "Mato Grosso do Sul"),
			entry("MT", "Mato Grosso"),
			entry("PA", "Pará"),
			entry("PB", "Paraíba"),
			entry("PE", "Pernambuco"),
			entry("PI", "Piauí"),
			entry("PR", "Paraná"),
			entry("RJ", "Rio de Janeiro"),
			entry("RN", "Rio Grande do Norte"),
			entry("RO", "Rondônia"),
			entry("RR", "Roraima"),
			entry("RS", "Rio Grande do Sul"),
			entry("SC", "Santa Catarina"),
			entry("SE", "Sergipe"),
			entry("SP", "São Paulo"),
			entry("TO", "Tocantins"));

	static Stream<String> codes() {
		return UFS.keySet().stream().sorted();
	}

	@Test
	@DisplayName("Dado a lista oficial, quando compara com o enum, então são as mesmas 27 siglas e nomes, e cada constante se chama como a sigla")
	void hasExactlyTheOfficialList() {
		// Arrange
		State[] values = State.values();

		// Act
		// toMap fails on a repeated code
		Map<String, String> actual = Arrays.stream(values)
				.collect(Collectors.toMap(State::getId, State::getDescription));

		// Assert
		assertThat(UFS).hasSize(27);
		assertThat(actual).containsExactlyInAnyOrderEntriesOf(UFS);
		assertThat(values).allSatisfy(value -> assertThat(value.name()).isEqualTo(value.getId()));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("codes")
	@DisplayName("Dado uma sigla válida, quando chama fromId, então devolve a constante dela")
	void returnsConstantForEachCode(String code) {
		// Arrange (the code comes from the list)

		// Act
		State result = State.fromId(code);

		// Assert
		assertThat(result.name()).isEqualTo(code);
		assertThat(result.getId()).isEqualTo(code);
		assertThat(result.getDescription()).isEqualTo(UFS.get(code));
	}

	@ParameterizedTest(name = "\"{0}\"")
	@ValueSource(strings = { "TT", "mg", " MG", "MG ", "" })
	@DisplayName("Dado um código fora da lista (inexistente, minúsculo, com espaço ou vazio), quando chama fromId, então lança InvalidEnumValueException com as 27 siglas")
	void throwsForAnythingElse(String code) {
		// Act
		Throwable thrown = catchThrowable(() -> State.fromId(code));

		// Assert
		assertThat(thrown).isInstanceOf(InvalidEnumValueException.class);
		assertThat(acceptedCodesIn(thrown)).containsExactlyInAnyOrderElementsOf(UFS.keySet());
	}

	@Test
	@DisplayName("Dado null, quando chama fromId, então devolve null (obrigatoriedade é regra do DTO)")
	void returnsNullForNull() {
		// Arrange
		String code = null;

		// Act
		State result = State.fromId(code);

		// Assert
		assertThat(result).isNull();
	}

	// Reads only the list after "Valores aceitos: " from the message; the order is not part of the contract
	private static List<String> acceptedCodesIn(Throwable thrown) {
		String message = thrown.getMessage();
		String list = message.substring(message.indexOf("Valores aceitos: ") + "Valores aceitos: ".length());
		return List.of(list.substring(0, list.length() - 1).split(", "));
	}
}
