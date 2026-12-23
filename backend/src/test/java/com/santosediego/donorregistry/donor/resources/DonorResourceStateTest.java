package com.santosediego.donorregistry.donor.resources;

import static com.santosediego.donorregistry.support.DonorRequests.minimalBody;
import static com.santosediego.donorregistry.support.DonorRequests.validAddress;
import static com.santosediego.donorregistry.support.ErrorAssertions.assertFieldErrors;
import static com.santosediego.donorregistry.support.ErrorAssertions.assertStandardError;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.apache.commons.csv.CSVRecord;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;
import com.santosediego.donorregistry.donor.dto.DonorDTO;
import com.santosediego.donorregistry.donor.entities.Donor;
import com.santosediego.donorregistry.donor.repositories.DonorRepository;
import com.santosediego.donorregistry.support.ApiTestSupport;
import com.santosediego.donorregistry.support.CsvFiles;
import com.santosediego.donorregistry.support.DonorDatabase;
import com.santosediego.donorregistry.support.DonorRequests;
import com.santosediego.donorregistry.support.TestCpf;

import tools.jackson.databind.json.JsonMapper;

/** The address state (UF) on the donor API: what writing accepts, and old values that stay readable. */
class DonorResourceStateTest extends ApiTestSupport {

	// Written by hand on purpose: taken from the enum, a missing UF would not be noticed
	private static final List<String> UFS = List.of(
			"AC", "AL", "AM", "AP", "BA", "CE", "DF", "ES", "GO",
			"MA", "MG", "MS", "MT", "PA", "PB", "PE", "PI", "PR",
			"RJ", "RN", "RO", "RR", "RS", "SC", "SE", "SP", "TO");

	private final JdbcTemplate jdbc;
	private final DonorDatabase db;

	@Autowired
	DonorResourceStateTest(MockMvc mockMvc, DonorRepository repository, JsonMapper jsonMapper, JdbcTemplate jdbc) {
		super(mockMvc, repository, jsonMapper);
		this.jdbc = jdbc;
		this.db = new DonorDatabase(repository, jdbc);
	}

	static Stream<String> ufs() {
		return UFS.stream();
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("ufs")
	@DisplayName("Dado uma das 27 siglas, quando faço POST /donors, então devolve 201 com a mesma sigla e grava")
	void acceptsEachState(String uf) throws Exception {
		// Arrange
		Map<String, Object> body = bodyWithState(uf);

		// Act
		ResultActions result = postDonor(body);

		// Assert
		result.andExpect(status().isCreated()).andExpect(jsonPath("$.address.state").value(uf));
		Integer id = JsonPath.read(content(result), "$.id");
		assertThat(repository.findById(id.longValue()).orElseThrow().getAddress().getState()).isEqualTo(uf);
	}

	@ParameterizedTest(name = "\"{0}\"")
	@ValueSource(strings = { "TT", "mg", " MG" })
	@DisplayName("Dado uma UF fora da lista, quando faço POST /donors, então devolve 400 com as siglas aceitas e não grava doador nem endereço")
	void rejectsUnknownStateAndSavesNothing(String uf) throws Exception {
		// Arrange
		Map<String, Object> body = bodyWithState(uf);
		long donorsBefore = repository.count();
		long addressesBefore = addressCount();
		Instant before = Instant.now();

		// Act
		ResultActions result = postDonor(body);
		Instant after = Instant.now();

		// Assert
		assertInvalidState(result, uf, "/donors", before, after);
		assertThat(repository.count()).isEqualTo(donorsBefore);
		assertThat(addressCount()).isEqualTo(addressesBefore);
	}

	@ParameterizedTest(name = "\"{0}\"")
	@ValueSource(strings = { "", "  " })
	@DisplayName("Dado uma UF vazia ou só com espaços, quando faço POST /donors, então devolve 400 de campo obrigatório e não grava")
	void asksForTheStateWhenBlank(String uf) throws Exception {
		// Arrange
		Map<String, Object> body = bodyWithState(uf);
		long donorsBefore = repository.count();
		Instant before = Instant.now();

		// Act
		ResultActions result = postDonor(body);
		Instant after = Instant.now();

		// Assert
		assertStandardError(result, 400, "Dados inválidos", "Há campos com valores inválidos.", "/donors", before,
				after);
		assertFieldErrors(result, Map.of("address.state", "O estado é obrigatório."));
		assertThat(repository.count()).isEqualTo(donorsBefore);
	}

	@Test
	@DisplayName("Dado um doador com endereço, quando faço PUT com UF inválida e outros campos alterados, então devolve 400 e nada muda")
	void rejectedUpdateChangesNothing() throws Exception {
		// Arrange
		Long id = db.saveDonorWithAddress(TestCpf.next()).getId();
		DonorDTO snapshotBefore = snapshot(id);
		Map<String, Object> body = bodyWithState("TT");
		body.put("cpf", snapshotBefore.cpf());
		body.put("name", "Walter Skinner");
		body.put("phone", "31988887777");
		Instant before = Instant.now();

		// Act
		ResultActions result = putDonor(id, body);
		Instant after = Instant.now();

		// Assert
		assertInvalidState(result, "TT", "/donors/" + id, before, after);
		DonorDTO stored = snapshot(id);
		assertThat(stored.name()).isEqualTo("Fox Mulder");
		assertThat(stored.address().street()).isEqualTo("Rua Um");
		// Every other field too, updatedAt included
		assertThat(stored).isEqualTo(snapshotBefore);
	}

	@Test
	@DisplayName("Dado um doador antigo com UF TT no banco, quando consulto, listo e exporto, então ele aparece com a UF como gravada")
	void oldInvalidStateStaysReadable() throws Exception {
		// Arrange
		Donor donor = saveDonorWithOldState();
		String maskedCpf = donor.getCpf().replaceAll("(\\d{3})(\\d{3})(\\d{3})(\\d{2})", "$1.$2.$3-$4");

		// Act
		ResultActions byId = mockMvc.perform(get("/donors/{id}", donor.getId()));
		ResultActions list = mockMvc.perform(get("/donors").param("search", donor.getCpf()));
		ResultActions export = mockMvc.perform(get("/donors/export"));

		// Assert
		byId.andExpect(status().isOk()).andExpect(jsonPath("$.address.state").value("TT"));
		list.andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(1))
				.andExpect(jsonPath("$.content[0].id").value(donor.getId()));
		export.andExpect(status().isOk());
		List<CSVRecord> lines = CsvFiles.donorLines(content(export)).stream()
				.filter(line -> line.get("CPF").equals(maskedCpf)).toList();
		assertThat(lines).hasSize(1);
		assertThat(lines.getFirst().get("UF")).isEqualTo("TT");
	}

	@Test
	@DisplayName("Dado um doador antigo com UF TT, quando faço PUT sem corrigir a UF, então devolve 400; corrigindo, devolve 200 e grava")
	void oldInvalidStateMustBeFixedToUpdate() throws Exception {
		// Arrange
		Donor donor = saveDonorWithOldState();
		Long id = donor.getId();
		DonorDTO snapshotBefore = snapshot(id);
		Map<String, Object> unfixed = DonorRequests.bodyOf(donor);
		unfixed.put("phone", "31988887777");
		Map<String, Object> fixed = DonorRequests.bodyOf(donor);
		fixed.put("phone", "31988887777");
		@SuppressWarnings("unchecked")
		Map<String, Object> fixedAddress = (Map<String, Object>) fixed.get("address");
		fixedAddress.put("state", "MG");
		Instant before = Instant.now();

		// Act
		ResultActions refused = putDonor(id, unfixed);
		Instant after = Instant.now();
		DonorDTO afterRefusal = snapshot(id);
		ResultActions accepted = putDonor(id, fixed);

		// Assert
		assertInvalidState(refused, "TT", "/donors/" + id, before, after);
		assertThat(afterRefusal).isEqualTo(snapshotBefore);
		accepted.andExpect(status().isOk()).andExpect(jsonPath("$.address.state").value("MG"));
		assertThat(snapshot(id).address().state()).isEqualTo("MG");
		assertThat(snapshot(id).phone()).isEqualTo("31988887777");
	}

	private static Map<String, Object> bodyWithState(String uf) {
		Map<String, Object> address = validAddress();
		address.put("state", uf);
		Map<String, Object> body = minimalBody();
		body.put("address", address);
		return body;
	}

	// Written with SQL: the API no longer lets this value in
	private Donor saveDonorWithOldState() {
		Long id = db.saveDonorWithAddress(TestCpf.next()).getId();
		assertThat(jdbc.update("UPDATE tb_address SET state = 'TT' WHERE donor_id = ?", id)).isEqualTo(1);
		return repository.findById(id).orElseThrow();
	}

	private DonorDTO snapshot(Long id) {
		return new DonorDTO(repository.findById(id).orElseThrow());
	}

	private long addressCount() {
		return jdbc.queryForObject("SELECT COUNT(*) FROM tb_address", Long.class);
	}

	private ResultActions postDonor(Map<String, Object> body) throws Exception {
		return mockMvc.perform(post("/donors").contentType(MediaType.APPLICATION_JSON).content(json(body)));
	}

	private ResultActions putDonor(Long id, Map<String, Object> body) throws Exception {
		return mockMvc.perform(put("/donors/{id}", id).contentType(MediaType.APPLICATION_JSON).content(json(body)));
	}

	private static String content(ResultActions result) throws Exception {
		return result.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
	}

	// The standard error, with every UF in the list, in any order: the order is not part of the contract
	private static void assertInvalidState(ResultActions result, String uf, String path, Instant before,
			Instant after) throws Exception {
		String message = JsonPath.read(content(result), "$.message");
		assertStandardError(result, 400, "Requisição inválida", message, path, before, after);
		String prefix = "Valor inválido para estado: '" + uf + "'. Valores aceitos: ";
		assertThat(message).startsWith(prefix).endsWith(".");
		assertThat(message.substring(prefix.length(), message.length() - 1).split(", "))
				.containsExactlyInAnyOrderElementsOf(UFS);
		result.andExpect(jsonPath("$.errors").doesNotExist());
	}
}
