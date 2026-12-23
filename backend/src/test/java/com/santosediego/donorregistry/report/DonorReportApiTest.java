package com.santosediego.donorregistry.report;

import static com.santosediego.donorregistry.support.ErrorAssertions.assertStandardError;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;
import com.santosediego.donorregistry.donor.entities.Address;
import com.santosediego.donorregistry.donor.entities.Donor;
import com.santosediego.donorregistry.donor.repositories.DonorRepository;
import com.santosediego.donorregistry.settings.LogoImages;
import com.santosediego.donorregistry.support.ApiTestSupport;
import com.santosediego.donorregistry.support.TestCpf;

import jakarta.persistence.EntityManagerFactory;
import tools.jackson.databind.json.JsonMapper;

/**
 * GET /donors/ids and POST /reports/donors. Its own H2 without the seed donors (Liquibase context
 * "prod"), so each test knows every donor. Hibernate statistics on, to count the queries.
 * Non-ASCII text is written as escapes so the reader can see it.
 */
@SpringBootTest(properties = {
		"spring.datasource.url=jdbc:h2:mem:donor_registry_report_test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
		"spring.liquibase.contexts=prod",
		"spring.jpa.properties.hibernate.generate_statistics=true",
		"logging.level.org.hibernate.engine.internal.StatisticalLoggingSessionEventListener=WARN" })
class DonorReportApiTest extends ApiTestSupport {

	private static final String LIMIT_MESSAGE = "A busca tem mais de 500 doadores. Refine a busca: o relatório aceita até 500.";
	private static final String JOAO = "Jo\u00e3o da Silva";
	private static final String CONCEICAO = "Maria da Concei\u00e7\u00e3o";

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private EntityManagerFactory entityManagerFactory;

	@Autowired
	DonorReportApiTest(MockMvc mockMvc, DonorRepository repository, JsonMapper jsonMapper) {
		super(mockMvc, repository, jsonMapper);
	}

	@BeforeEach
	@AfterEach
	void emptyTheSettingsAndTheLogo() {
		jdbc.update("UPDATE tb_entity_logo SET content = NULL, content_type = NULL, updated_at = NULL");
		jdbc.update("UPDATE tb_entity_settings SET name = NULL, phone = NULL, email = NULL, updated_at = NULL");
	}

	private Donor save(String name) {
		return repository.save(newDonor(TestCpf.next(), name));
	}

	private Donor saveWithAddress(String name) {
		Donor donor = newDonor(TestCpf.next(), name);
		Address address = new Address();
		address.setStreet("Rua Um");
		address.setNumber("10");
		address.setComplement("Fundos");
		address.setNeighborhood("Jardim");
		address.setZipCode("30140071");
		address.setCity("Belo Horizonte");
		address.setState("MG");
		donor.setAddress(address);
		return repository.save(donor);
	}

	// Names go down while ids go up, so an order by id would be noticed
	private List<Donor> saveDonors(int howMany) {
		List<Donor> donors = new ArrayList<>();
		for (int i = 1; i <= howMany; i++) {
			donors.add(newDonor(TestCpf.next(), "Doador " + (10_000 - i)));
		}
		return repository.saveAll(donors);
	}

	private ResultActions ids(String search) throws Exception {
		return mockMvc.perform(search == null ? get("/donors/ids") : get("/donors/ids").param("search", search));
	}

	private ResultActions report(String body) throws Exception {
		return mockMvc.perform(post("/reports/donors").contentType(MediaType.APPLICATION_JSON).content(body));
	}

	private ResultActions report(List<Long> ids) throws Exception {
		return report(json(java.util.Map.of("ids", ids)));
	}

	private static List<Long> idsOf(List<Donor> donors) {
		return donors.stream().map(Donor::getId).toList();
	}

	private static String body(ResultActions result) throws Exception {
		return result.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
	}

	// Reads a list of the response as text or numbers, whatever type the JSON reader chose
	private static List<Long> longs(ResultActions result, String path) throws Exception {
		return JsonPath.<List<Number>>read(body(result), path).stream().map(Number::longValue).toList();
	}

	private static List<String> texts(ResultActions result, String path) throws Exception {
		return JsonPath.read(body(result), path);
	}

	private Statistics statistics() {
		return entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
	}

	@Test
	@DisplayName("R-2: Dado doadores com nomes fora da ordem dos ids, quando pede os ids sem busca, então saem na ordem da listagem (e /donors/ids não é lido como id)")
	void idsFollowTheOrderOfTheList() throws Exception {
		// Arrange
		Donor carla = save("Carla");
		Donor ana = save("Ana");
		Donor bruno = save("Bruno");

		// Act
		ResultActions result = ids(null);
		String listed = body(mockMvc.perform(get("/donors")));

		// Assert
		result.andExpect(status().isOk()).andExpect(jsonPath("$.total").value(3));
		List<Integer> expected = JsonPath.read(listed, "$.content[*].id");
		assertThat(JsonPath.<List<Integer>>read(body(result), "$.ids")).isEqualTo(expected)
				.containsExactly(ana.getId().intValue(), bruno.getId().intValue(), carla.getId().intValue());
	}

	@Test
	@DisplayName("R-2: Dado doadores, quando busca por nome sem acento, por CPF com e sem máscara e sem resultado, então vale a regra da listagem")
	void idsUseTheSameSearchAsTheList() throws Exception {
		// Arrange
		Donor joao = save(JOAO);
		Donor maria = save(CONCEICAO);
		save("Outra Pessoa");
		String cpf = maria.getCpf();
		String masked = cpf.substring(0, 3) + "." + cpf.substring(3, 6) + "." + cpf.substring(6, 9) + "-" + cpf.substring(9);

		// Act
		ResultActions byName = ids("joao");
		ResultActions byAccentlessName = ids("conceicao");
		ResultActions byMaskedCpf = ids(masked);
		ResultActions byPlainCpf = ids(cpf);
		ResultActions none = ids("ninguem com este nome");

		// Assert
		byName.andExpect(jsonPath("$.total").value(1)).andExpect(jsonPath("$.ids[0]").value(joao.getId()));
		byAccentlessName.andExpect(jsonPath("$.ids[0]").value(maria.getId()));
		byMaskedCpf.andExpect(jsonPath("$.total").value(1)).andExpect(jsonPath("$.ids[0]").value(maria.getId()));
		byPlainCpf.andExpect(jsonPath("$.total").value(1)).andExpect(jsonPath("$.ids[0]").value(maria.getId()));
		none.andExpect(status().isOk()).andExpect(jsonPath("$.total").value(0)).andExpect(jsonPath("$.ids").isEmpty());
	}

	@Test
	@DisplayName("R-3: Dado 500 resultados, quando pede os ids, então 200; com 501, então 400 com a mensagem do limite")
	void idsAcceptFiveHundredAndRefuseFiveHundredAndOne() throws Exception {
		// Arrange
		saveDonors(500);

		// Act
		ResultActions atTheLimit = ids(null);
		save("Mais um");
		Instant before = Instant.now();
		ResultActions overTheLimit = ids(null);

		// Assert
		atTheLimit.andExpect(status().isOk()).andExpect(jsonPath("$.total").value(500))
				.andExpect(jsonPath("$.ids.length()").value(500));
		assertStandardError(overTheLimit, 400, "Requisição inválida", LIMIT_MESSAGE, "/donors/ids", before,
				Instant.now());
	}

	@Test
	@DisplayName("R-4: Dado três doadores (um sem endereço) e ids fora de ordem, quando gera o relatório, então saem todos os campos, por nome, com data de emissão e sem cache")
	void reportHasEveryFieldOrderedByName() throws Exception {
		// Arrange
		Donor zelia = saveWithAddress("Z\u00e9lia");
		Donor bruno = save("Bruno");
		Donor ana = saveWithAddress("Ana");
		Instant before = Instant.now();

		// Act
		ResultActions result = report(List.of(zelia.getId(), ana.getId(), bruno.getId()));

		// Assert
		result.andExpect(status().isOk()).andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
				.andExpect(jsonPath("$.total").value(3)).andExpect(jsonPath("$.notFound").isEmpty())
				.andExpect(jsonPath("$.donors[0].id").value(ana.getId()))
				.andExpect(jsonPath("$.donors[0].cpf").value(ana.getCpf()))
				.andExpect(jsonPath("$.donors[0].birthDate").value("1985-03-10"))
				.andExpect(jsonPath("$.donors[0].gender").value("M"))
				.andExpect(jsonPath("$.donors[0].phone").value("21987654321"))
				.andExpect(jsonPath("$.donors[0].createdAt").isNotEmpty())
				.andExpect(jsonPath("$.donors[0].address.street").value("Rua Um"))
				.andExpect(jsonPath("$.donors[0].address.number").value("10"))
				.andExpect(jsonPath("$.donors[0].address.complement").value("Fundos"))
				.andExpect(jsonPath("$.donors[0].address.neighborhood").value("Jardim"))
				.andExpect(jsonPath("$.donors[0].address.zipCode").value("30140071"))
				.andExpect(jsonPath("$.donors[0].address.city").value("Belo Horizonte"))
				.andExpect(jsonPath("$.donors[0].address.state").value("MG"))
				.andExpect(jsonPath("$.donors[1].name").value("Bruno"))
				.andExpect(jsonPath("$.donors[1].address").value((Object) null));
		assertThat(texts(result, "$.donors[*].name")).containsExactly("Ana", "Bruno", "Z\u00e9lia");
		Instant issuedAt = Instant.parse(JsonPath.read(body(result), "$.issuedAt"));
		assertThat(issuedAt).isBetween(before, Instant.now());
	}

	@Test
	@DisplayName("R-5: Dado ids repetidos e um id inexistente repetido ([99, 99]), quando gera o relatório, então cada doador sai uma vez e notFound traz um só 99")
	void repeatedIdsAreUnitedAndMissingOnesGoToNotFound() throws Exception {
		// Arrange
		Donor ana = save("Ana");
		Donor bruno = save("Bruno");

		// Act
		ResultActions result = report(List.of(bruno.getId(), ana.getId(), bruno.getId(), 99L, 99L));

		// Assert
		result.andExpect(status().isOk()).andExpect(jsonPath("$.total").value(2));
		assertThat(longs(result, "$.donors[*].id")).containsExactly(ana.getId(), bruno.getId());
		assertThat(longs(result, "$.notFound")).containsExactly(99L);
	}

	@Test
	@DisplayName("R-5: Dado só ids que não existem, quando gera o relatório, então 200 com donors vazio e notFound cheio, em ordem")
	void onlyMissingIdsGiveAnEmptyReport() throws Exception {
		// Act
		ResultActions result = report(List.of(99L, 98L));

		// Assert
		result.andExpect(status().isOk()).andExpect(jsonPath("$.total").value(0))
				.andExpect(jsonPath("$.donors").isEmpty());
		assertThat(longs(result, "$.notFound")).containsExactly(98L, 99L);
	}

	static Stream<Arguments> invalidBodies() {
		String manyIds = String.join(",", Collections.nCopies(501, "1"));
		return Stream.of(
				Arguments.of(Named.of("lista vazia", "{\"ids\":[]}")),
				Arguments.of(Named.of("501 ids (repetidos contam)", "{\"ids\":[" + manyIds + "]}")),
				Arguments.of(Named.of("ids nulo", "{\"ids\":null}")),
				Arguments.of(Named.of("sem o campo ids", "{}")),
				Arguments.of(Named.of("id nulo na lista", "{\"ids\":[1,null]}")),
				Arguments.of(Named.of("id zero", "{\"ids\":[0]}")),
				Arguments.of(Named.of("id negativo", "{\"ids\":[-5]}")),
				Arguments.of(Named.of("texto no lugar do número", "{\"ids\":[\"abc\"]}")),
				Arguments.of(Named.of("corpo que não é JSON", "isto não é json")));
	}

	@ParameterizedTest
	@MethodSource("invalidBodies")
	@DisplayName("R-6: Dado um corpo fora das regras, quando gera o relatório, então 400 no formato padrão")
	void invalidRequestsAreRefused(String body) throws Exception {
		// Arrange
		Instant before = Instant.now();

		// Act
		ResultActions result = report(body);

		// Assert
		result.andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.path").value("/reports/donors"));
		assertThat(Instant.parse(JsonPath.read(body(result), "$.timestamp"))).isBetween(before, Instant.now());
	}

	@Test
	@DisplayName("R-6: Dado 500 ids, quando gera o relatório, então é aceito")
	void fiveHundredIdsAreAccepted() throws Exception {
		// Arrange
		List<Long> five = IntStream.rangeClosed(1_000_001, 1_000_500).mapToObj(Long::valueOf).toList();

		// Act
		ResultActions result = report(five);

		// Assert
		result.andExpect(status().isOk()).andExpect(jsonPath("$.total").value(0))
				.andExpect(jsonPath("$.notFound.length()").value(500));
	}

	@Test
	@DisplayName("R-7: Dado configurações vazias, quando gera o relatório, então entity vem com campos nulos e hasLogo falso")
	void emptySettingsGiveAnEmptyEntity() throws Exception {
		// Act
		ResultActions result = report(List.of(1L));

		// Assert
		result.andExpect(status().isOk()).andExpect(jsonPath("$.entity.name").value((Object) null))
				.andExpect(jsonPath("$.entity.phone").value((Object) null))
				.andExpect(jsonPath("$.entity.email").value((Object) null))
				.andExpect(jsonPath("$.entity.hasLogo").value(false));
	}

	@Test
	@DisplayName("R-7: Dado nome, telefone, e-mail e logo gravados, quando gera o relatório, então entity os traz e hasLogo é verdadeiro sem a imagem")
	void theEntityComesFromTheSettings() throws Exception {
		// Arrange
		jdbc.update("UPDATE tb_entity_settings SET name = ?, phone = ?, email = ?", "Entidade Fictícia",
				"11912345678", "contato@exemplo.invalid");
		byte[] logo = LogoImages.png(8, 8);
		jdbc.update("UPDATE tb_entity_logo SET content = ?, content_type = 'image/png'", logo);

		// Act
		ResultActions result = report(List.of(1L));

		// Assert
		result.andExpect(status().isOk()).andExpect(jsonPath("$.entity.name").value("Entidade Fictícia"))
				.andExpect(jsonPath("$.entity.phone").value("11912345678"))
				.andExpect(jsonPath("$.entity.email").value("contato@exemplo.invalid"))
				.andExpect(jsonPath("$.entity.hasLogo").value(true));
		java.util.Map<String, Object> entity = JsonPath.read(body(result), "$.entity");
		assertThat(entity.keySet()).containsExactlyInAnyOrder("name", "phone", "email", "updatedAt", "hasLogo");
		assertThat(body(result)).doesNotContain(java.util.Base64.getEncoder().encodeToString(logo));
	}

	@Test
	@DisplayName("R-8: Dado 1 e depois 500 doadores, quando gera o relatório e lista os ids, então o número de consultas é o mesmo")
	void theNumberOfQueriesDoesNotGrowWithTheDonors() throws Exception {
		// Arrange
		Donor first = saveWithAddress("Primeiro");
		Statistics statistics = statistics();
		statistics.clear();
		report(List.of(first.getId())).andExpect(status().isOk());
		long reportWithOne = statistics.getPrepareStatementCount();
		statistics.clear();
		ids(null).andExpect(status().isOk());
		long idsWithOne = statistics.getPrepareStatementCount();
		List<Long> five = new ArrayList<>(idsOf(saveDonors(499)));
		five.add(first.getId());

		// Act
		statistics.clear();
		report(five).andExpect(status().isOk()).andExpect(jsonPath("$.total").value(500));
		long reportWithFiveHundred = statistics.getPrepareStatementCount();
		statistics.clear();
		ids(null).andExpect(status().isOk()).andExpect(jsonPath("$.total").value(500));
		long idsWithFiveHundred = statistics.getPrepareStatementCount();

		// Assert
		assertThat(reportWithFiveHundred).isEqualTo(reportWithOne).isEqualTo(3);
		assertThat(idsWithFiveHundred).isEqualTo(idsWithOne).isEqualTo(1);
	}

	@Test
	@ExtendWith(OutputCaptureExtension.class)
	@DisplayName("R-10: Dado um relatório com id inexistente e uma lista de ids, quando gera, então o log tem só as contagens")
	void theLogHasOnlyCounts(CapturedOutput output) throws Exception {
		// Arrange
		Donor donor = save("Fulana Sigilosa");
		long missing = 987_654L;

		// Act
		report(List.of(donor.getId(), missing)).andExpect(status().isOk());
		ids("sigilosa").andExpect(status().isOk());

		// Assert
		assertThat(output.getAll()).contains("Report generated (count=1, notFound=1)")
				.contains("Donor ids listed (count=1)").doesNotContain("Sigilosa").doesNotContain(donor.getCpf())
				.doesNotContain(String.valueOf(missing));
	}
}
