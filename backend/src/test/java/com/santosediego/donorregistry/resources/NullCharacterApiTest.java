package com.santosediego.donorregistry.resources;

import static com.santosediego.donorregistry.support.DonorRequests.fullBody;
import static com.santosediego.donorregistry.support.DonorRequests.minimalBody;
import static com.santosediego.donorregistry.support.DonorRequests.validAddress;
import static com.santosediego.donorregistry.support.ErrorAssertions.assertStandardError;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.net.URI;
import java.time.Instant;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.santosediego.donorregistry.donor.entities.Donor;
import com.santosediego.donorregistry.donor.repositories.DonorRepository;
import com.santosediego.donorregistry.support.ApiTestSupport;
import com.santosediego.donorregistry.support.TestCpf;

import tools.jackson.databind.json.JsonMapper;

/**
 * The null character (U+0000) in any text that comes from outside. PostgreSQL cannot store it (500),
 * while the H2 of the tests accepts and saves it: so here the red is the API ANSWERING 2xx. The null
 * always goes as the JSON escape (backslash u0000) or as %00 in the URL, never as a raw byte.
 */
class NullCharacterApiTest extends ApiTestSupport {

	private static final String MESSAGE = "O texto enviado contém um caractere inválido (caractere nulo).";
	private static final String NULL = "\u0000";

	@Autowired
	NullCharacterApiTest(MockMvc mockMvc, DonorRepository repository, JsonMapper jsonMapper) {
		super(mockMvc, repository, jsonMapper);
	}

	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = { "name", "rg", "address.street", "address.number", "address.complement",
			"address.neighborhood", "address.city" })
	@DisplayName("A-1: Dado um texto com o caractere nulo no meio, quando faço POST /donors, então 400 no formato padrão e nada é gravado")
	void postWithNullCharacterIsRefusedAndNothingIsSaved(String field) throws Exception {
		// Arrange
		Map<String, Object> body = fullBody();
		putField(body, field, "Ab" + NULL + "cd");
		long countBefore = repository.count();
		Instant before = Instant.now();

		// Act
		ResultActions result = mockMvc.perform(post("/donors").contentType(MediaType.APPLICATION_JSON)
				.content(json(body)));
		Instant after = Instant.now();

		// Assert
		assertStandardError(result, 400, "Requisição inválida", MESSAGE, "/donors", before, after);
		assertThat(repository.count()).isEqualTo(countBefore);
	}

	@Test
	@DisplayName("A-1: Dado um doador gravado, quando faço PUT com o caractere nulo no nome, então 400 no formato padrão e o doador não muda")
	void putWithNullCharacterIsRefusedAndTheDonorStaysTheSame() throws Exception {
		// Arrange
		Donor saved = repository.saveAndFlush(newDonor(TestCpf.next(), "Dana Scully"));
		Map<String, Object> body = minimalBody();
		body.put("name", "Dana" + NULL + "Scully");
		Instant before = Instant.now();

		// Act
		ResultActions result = mockMvc.perform(put("/donors/" + saved.getId())
				.contentType(MediaType.APPLICATION_JSON).content(json(body)));
		Instant after = Instant.now();

		// Assert
		assertStandardError(result, 400, "Requisição inválida", MESSAGE, "/donors/" + saved.getId(), before, after);
		assertThat(repository.findById(saved.getId()).orElseThrow().getName()).isEqualTo("Dana Scully");
	}

	@Test
	@DisplayName("A-1: Dado texto válido com acento, espaço não separável e emoji, quando faço POST /donors, então é gravado exatamente como veio")
	void validTextWithAccentsNoBreakSpaceAndEmojiIsNotChanged() throws Exception {
		// Arrange
		String name = "Zoë Ânima Souza 😀";
		String city = "São João del-Rei 🌵";
		Map<String, Object> body = minimalBody();
		body.put("name", name);
		Map<String, Object> address = validAddress();
		address.put("city", city);
		body.put("address", address);

		// Act
		ResultActions result = mockMvc.perform(post("/donors").contentType(MediaType.APPLICATION_JSON)
				.content(json(body)));

		// Assert
		result.andExpect(status().isCreated()).andExpect(jsonPath("$.name").value(name))
				.andExpect(jsonPath("$.address.city").value(city));
	}

	@ParameterizedTest(name = "GET {0}")
	@ValueSource(strings = { "/donors", "/donors/ids" })
	@DisplayName("A-2: Dado %00 no parâmetro search, quando faço a busca, então 400 no formato padrão")
	void searchWithNullCharacterIsRefused(String path) throws Exception {
		// Arrange
		Instant before = Instant.now();

		// Act (a URI, para o MockMvc não codificar o % de novo)
		ResultActions result = mockMvc.perform(get(URI.create(path + "?search=ab%00cd")));
		Instant after = Instant.now();

		// Assert
		assertStandardError(result, 400, "Requisição inválida", MESSAGE, path, before, after);
	}

	@ParameterizedTest(name = "GET {0}")
	@ValueSource(strings = { "/donors", "/donors/ids" })
	@DisplayName("A-2: Dado o texto literal %00 (enviado como %2500), quando faço a busca, então 200: não é o caractere nulo")
	void searchWithTheLiteralTextPercentZeroZeroIsAccepted(String path) throws Exception {
		// Act
		ResultActions result = mockMvc.perform(get(URI.create(path + "?search=%2500")));

		// Assert
		result.andExpect(status().isOk());
	}

	@ParameterizedTest(name = "{0} {1}")
	@CsvSource({ "PUT,/settings", "POST,/auth/login", "POST,/auth/password", "POST,/auth/recovery" })
	@DisplayName("A-1: Dado o caractere nulo em campos de outros DTOs, quando envio o JSON, então a mesma resposta 400: a proteção é central")
	void theProtectionDoesNotDependOnTheDto(String method, String path) throws Exception {
		// Arrange
		String body = switch (path) {
			case "/settings" -> "{\"name\":\"ONG\\u0000Teste\"}";
			case "/auth/login" -> "{\"username\":\"ad\\u0000min\",\"password\":\"x\"}";
			case "/auth/password" -> "{\"currentPassword\":\"a\\u0000b\",\"newPassword\":\"x\"}";
			default -> "{\"recoveryCode\":\"AB\\u0000CD\",\"newPassword\":\"x\"}";
		};
		Instant before = Instant.now();

		// Act
		ResultActions result = mockMvc.perform(request(method, path).contentType(MediaType.APPLICATION_JSON)
				.content(body));
		Instant after = Instant.now();

		// Assert
		assertStandardError(result, 400, "Requisição inválida", MESSAGE, path, before, after);
	}

	private static org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request(String method,
			String path) {
		return method.equals("PUT") ? put(path) : post(path);
	}

	@SuppressWarnings("unchecked")
	private static void putField(Map<String, Object> body, String field, String value) {
		if (field.startsWith("address.")) {
			((Map<String, Object>) body.get("address")).put(field.substring("address.".length()), value);
		} else {
			body.put(field, value);
		}
	}
}
