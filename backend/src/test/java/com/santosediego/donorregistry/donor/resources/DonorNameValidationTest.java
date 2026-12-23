package com.santosediego.donorregistry.donor.resources;

import static com.santosediego.donorregistry.support.DonorRequests.minimalBody;
import static com.santosediego.donorregistry.support.ErrorAssertions.assertFieldErrorList;
import static com.santosediego.donorregistry.support.ErrorAssertions.assertFieldErrors;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.santosediego.donorregistry.donor.repositories.DonorRepository;
import com.santosediego.donorregistry.support.ApiTestSupport;

import tools.jackson.databind.json.JsonMapper;

/** Limits of the donor name: 2 to 120 characters, no space at the edges. */
class DonorNameValidationTest extends ApiTestSupport {

	private static final String SIZE = "O nome deve ter entre 2 e 120 caracteres.";
	private static final String EDGES = "O nome não pode começar nem terminar com espaço.";

	@Autowired
	DonorNameValidationTest(MockMvc mockMvc, DonorRepository repository, JsonMapper jsonMapper) {
		super(mockMvc, repository, jsonMapper);
	}

	static Stream<Named<String>> acceptedNames() {
		return Stream.of(Named.of("2 caracteres", "Al"), Named.of("120 caracteres", "a".repeat(120)));
	}

	@ParameterizedTest
	@MethodSource("acceptedNames")
	@DisplayName("Dado um nome dentro dos limites, quando faço POST /donors, então cria com 201 e grava o nome como veio")
	void acceptsNameWithinTheLimits(String name) throws Exception {
		// Arrange
		Map<String, Object> body = minimalBody();
		body.put("name", name);

		// Act
		ResultActions result = create(body);

		// Assert
		result.andExpect(status().isCreated()).andExpect(jsonPath("$.name").value(name));
	}

	static Stream<Arguments> rejectedNames() {
		return Stream.of(
				Arguments.of(Named.of("1 caractere", "A"), SIZE),
				Arguments.of(Named.of("121 caracteres", "a".repeat(121)), SIZE),
				Arguments.of(Named.of("espaço no início", " Dana"), EDGES),
				Arguments.of(Named.of("espaço no fim", "Dana "), EDGES),
				Arguments.of(Named.of("três espaços", "   "), EDGES));
	}

	@ParameterizedTest
	@MethodSource("rejectedNames")
	@DisplayName("Dado um nome fora das regras, quando faço POST /donors, então devolve 400 com o erro no campo name e não grava")
	void rejectsNameOutsideTheRules(String name, String message) throws Exception {
		// Arrange
		Map<String, Object> body = minimalBody();
		body.put("name", name);
		long countBefore = repository.count();

		// Act
		ResultActions result = create(body);

		// Assert
		result.andExpect(status().isBadRequest());
		assertFieldErrors(result, Map.of("name", message));
		assertThat(repository.count()).isEqualTo(countBefore);
	}

	static Stream<Named<String>> namesBreakingBothRules() {
		return Stream.of(Named.of("vazio", ""), Named.of("um espaço", " "));
	}

	@ParameterizedTest
	@MethodSource("namesBreakingBothRules")
	@DisplayName("Dado um nome vazio ou de um espaço, quando faço POST /donors, então devolve 400 com os dois erros do nome")
	void reportsBothNameErrors(String name) throws Exception {
		// Arrange
		Map<String, Object> body = minimalBody();
		body.put("name", name);

		// Act
		ResultActions result = create(body);

		// Assert
		result.andExpect(status().isBadRequest());
		assertFieldErrorList(result, List.of(Map.entry("name", SIZE), Map.entry("name", EDGES)));
	}

	@Test
	@DisplayName("Dado um corpo sem nome, quando faço POST /donors, então devolve 400 só com o nome obrigatório")
	void requiresTheName() throws Exception {
		// Arrange
		Map<String, Object> body = minimalBody();
		body.remove("name");

		// Act
		ResultActions result = create(body);

		// Assert
		result.andExpect(status().isBadRequest());
		assertFieldErrors(result, Map.of("name", "O nome é obrigatório."));
	}

	private ResultActions create(Map<String, Object> body) throws Exception {
		return mockMvc.perform(post("/donors").contentType(MediaType.APPLICATION_JSON).content(json(body)));
	}
}
