package com.santosediego.donorregistry.donor.resources;

import static com.santosediego.donorregistry.support.ErrorAssertions.assertFieldErrors;
import static com.santosediego.donorregistry.support.ErrorAssertions.assertStandardError;
import static com.santosediego.donorregistry.support.ImportFiles.file;
import static com.santosediego.donorregistry.support.ImportFiles.line;
import static com.santosediego.donorregistry.support.ImportFiles.utf8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.data.domain.Limit;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.santosediego.donorregistry.donor.dto.DonorDTO;
import com.santosediego.donorregistry.donor.dto.DonorExportDTO;
import com.santosediego.donorregistry.donor.entities.Address;
import com.santosediego.donorregistry.donor.entities.Donor;
import com.santosediego.donorregistry.donor.repositories.DonorRepository;
import com.santosediego.donorregistry.donor.services.DonorService;
import com.santosediego.donorregistry.support.ApiTestSupport;
import com.santosediego.donorregistry.support.TestCpf;

import tools.jackson.databind.json.JsonMapper;

/** POST /donors/import. Its own H2 without the seed donors, so each test knows every donor. */
@SpringBootTest(properties = {
		"spring.datasource.url=jdbc:h2:mem:donor_registry_import_test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
		"spring.liquibase.contexts=prod" })
class DonorImportApiTest extends ApiTestSupport {

	private static final String PATH = "/donors/import";

	@MockitoSpyBean
	private DonorRepository spiedRepository;
	@MockitoSpyBean
	private DonorService spiedService;

	@Autowired
	DonorImportApiTest(MockMvc mockMvc, DonorRepository repository, JsonMapper jsonMapper) {
		super(mockMvc, repository, jsonMapper);
	}

	private ResultActions upload(String fileName, byte[] content) throws Exception {
		return mockMvc.perform(multipart(PATH).file(new MockMultipartFile("file", fileName, "text/csv", content)));
	}

	private ResultActions upload(String text) throws Exception {
		return upload("doadores.csv", utf8(text));
	}

	private static void assertImported(ResultActions result, int inserted, int skipped) throws Exception {
		result.andExpect(status().isOk()).andExpect(jsonPath("$.inserted").value(inserted))
				.andExpect(jsonPath("$.skipped").value(skipped));
	}

	private String export() throws Exception {
		return mockMvc.perform(get("/donors/export")).andReturn().getResponse()
				.getContentAsString(StandardCharsets.UTF_8);
	}

	private List<DonorExportDTO> stored() {
		return repository.findExportPage(0L, Limit.of(1_000));
	}

	private static Address address(String street, String number, String complement) {
		Address address = new Address();
		address.setStreet(street);
		address.setNumber(number);
		address.setComplement(complement);
		address.setNeighborhood("Jardim");
		address.setZipCode("01310100");
		address.setCity("São Paulo");
		address.setState("SP");
		return address;
	}

	@Test
	@DisplayName("I-2: Dado um arquivo exportado, quando apaga tudo e importa, então os campos voltam iguais; importar de novo só pula")
	void theExportedFileComesBackWithoutLoss() throws Exception {
		// Arrange
		Donor full = newDonor(TestCpf.next(), "João \"Zé\"; da Conceição");
		full.setRg("'-1");
		full.setBloodType("FO-");
		full.setWeight(new BigDecimal("70.5"));
		full.setMaritalStatus("UNI");
		full.setAddress(address("=HYPERLINK(\"http://exemplo.invalid\")", "-1", "linha 1\r\nlinha 2; fundos"));
		repository.save(full);
		repository.save(newDonor(TestCpf.next(), "Sem Nada Opcional"));
		Donor formula = newDonor(TestCpf.next(), "=1+1");
		formula.setRg("'abc");
		formula.setBloodType("SD");
		repository.save(formula);
		Donor apostrophe = newDonor(TestCpf.next(), "'=ja tinha apostrofo");
		apostrophe.setGender("OT");
		apostrophe.setPhone("3432220000");
		apostrophe.setAddress(address("Rua Um", "s/n", null));
		repository.save(apostrophe);
		List<DonorExportDTO> original = stored();
		String exported = export();
		repository.deleteAll();

		// Act
		ResultActions first = upload(exported);

		// Assert
		assertImported(first, 4, 0);
		assertThat(stored()).usingRecursiveFieldByFieldElementComparatorIgnoringFields("id").isEqualTo(original);
		assertThat(export()).isEqualTo(exported);
		assertImported(upload(exported), 0, 4);
		assertThat(repository.count()).isEqualTo(4);
	}

	@Test
	@DisplayName("I-3: Dado erro na linha 5 de 10, quando importa, então 400 com linha e coluna e nenhuma linha gravada")
	void oneBadLineSavesNothing() throws Exception {
		// Arrange
		List<Map<String, String>> lines = new ArrayList<>();
		for (int i = 0; i < 10; i++) {
			lines.add(line(TestCpf.next()));
		}
		lines.get(3).put("Telefone", "123"); // line 5 of the file
		Instant before = Instant.now();

		// Act
		ResultActions result = upload(file(lines));

		// Assert
		assertStandardError(result, 400, "Dados inválidos", "O arquivo tem linhas inválidas. Nada foi importado.",
				PATH, before, Instant.now());
		result.andExpect(jsonPath("$.totalErrors").value(1))
				.andExpect(jsonPath("$.errors.length()").value(1))
				.andExpect(jsonPath("$.errors[0].line").value(5))
				.andExpect(jsonPath("$.errors[0].column").value("Telefone"))
				.andExpect(jsonPath("$.errors[0].message").value("O telefone deve conter 10 ou 11 números."));
		assertThat(repository.count()).isZero();
	}

	@Test
	@DisplayName("I-3: Dado um CPF criado por outra requisição no meio, quando grava, então 409 e nem o primeiro bloco fica")
	void aFailureWhileSavingRollsEverythingBack() throws Exception {
		// Arrange: 600 lines, two blocks of saving; the CPF that already exists is in the second one
		String taken = TestCpf.next();
		repository.save(newDonor(taken, "Criado Por Outra Requisicao"));
		List<Map<String, String>> lines = new ArrayList<>();
		for (int i = 0; i < 600; i++) {
			lines.add(line(i == 550 ? taken : TestCpf.next()));
		}
		// The check does not see it, as if it was created right after
		doReturn(List.of()).when(spiedRepository).findExistingCpfs(any());
		Instant before = Instant.now();

		// Act
		ResultActions result = upload(file(lines));

		// Assert
		assertStandardError(result, 409, "Conflito",
				"Um CPF do arquivo foi cadastrado durante a importação. Nada foi gravado. Tente de novo.", PATH,
				before, Instant.now());
		assertThat(repository.count()).isEqualTo(1);
	}

	@Test
	@DisplayName("I-4: Dado CPF repetido no arquivo, recusa citando as duas linhas; CPF já cadastrado é pulado e não muda")
	void repeatedCpfRefusesTheFileAndExistingDonorsAreSkipped() throws Exception {
		// Arrange
		String existing = TestCpf.next();
		Long id = repository.save(newDonor(existing, "Nome Original")).getId();
		DonorDTO before = new DonorDTO(repository.findById(id).orElseThrow());
		String repeated = TestCpf.next();
		Map<String, String> changed = line(existing);
		changed.put("Nome", "Nome Trocado No Arquivo");

		// Act
		ResultActions refused = upload(file(line(repeated), line(TestCpf.next()), line(repeated)));
		long afterRefusal = repository.count();
		ResultActions accepted = upload(file(changed, line(TestCpf.next())));

		// Assert
		refused.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[*].line").value(org.hamcrest.Matchers.contains(2, 4)))
				.andExpect(jsonPath("$.errors[0].message").value("CPF repetido no arquivo (linhas 2 e 4)."))
				.andExpect(jsonPath("$.errors[1].message").value("CPF repetido no arquivo (linhas 2 e 4)."));
		assertThat(afterRefusal).isEqualTo(1);
		assertImported(accepted, 1, 1);
		assertThat(new DonorDTO(repository.findById(id).orElseThrow())).isEqualTo(before);
	}

	@Test
	@DisplayName("I-11: Dado 5 MB aceita; 1 byte a mais dá 413; arquivo vazio e parte ausente dão 400")
	void limitsTheSizeAndRequiresAFile() throws Exception {
		// Arrange: header and blank lines up to the exact size
		byte[] header = utf8(file());
		byte[] atTheLimit = Arrays.copyOf(header, 5 * 1_048_576);
		Arrays.fill(atTheLimit, header.length, atTheLimit.length, (byte) '\n');
		byte[] oneMore = Arrays.copyOf(atTheLimit, atTheLimit.length + 1);
		oneMore[oneMore.length - 1] = '\n';
		Instant before = Instant.now();

		// Act
		ResultActions accepted = upload("doadores.csv", atTheLimit);
		ResultActions tooLarge = upload("doadores.csv", oneMore);
		ResultActions empty = upload("doadores.csv", new byte[0]);
		ResultActions missing = mockMvc.perform(multipart(PATH));

		// Assert
		assertImported(accepted, 0, 0);
		assertStandardError(tooLarge, 413, "Arquivo grande demais",
				"O arquivo enviado é grande demais. O limite é 5 MB.", PATH, before, Instant.now());
		empty.andExpect(status().isBadRequest());
		assertFieldErrors(empty, Map.of("file", "O arquivo está vazio."));
		missing.andExpect(status().isBadRequest());
		assertFieldErrors(missing, Map.of("file", "Envie o arquivo no campo \"file\"."));
	}

	@Test
	@ExtendWith(OutputCaptureExtension.class)
	@DisplayName("I-13: Dado uma importação e uma recusa, quando olha o log, então há só as contagens, sem valores nem nome de arquivo")
	void logsOnlyCounts(CapturedOutput output) throws Exception {
		// Arrange
		String cpf = TestCpf.next();
		Map<String, String> good = line(cpf);
		good.put("Nome", "Nome Que Nao Vai Ao Log");
		Map<String, String> bad = line(TestCpf.next());
		bad.put("Gênero", "Valor Que Nao Vai Ao Log");
		String fileName = "../x-arquivo-que-nao-vai-ao-log.csv";

		// Act
		upload(fileName, utf8(file(good)));
		upload(fileName, utf8(file(bad)));

		// Assert
		assertThat(output.getAll())
				.contains("Donors imported (inserted=1, skipped=0)", "Donor import rejected (errors=1)")
				.doesNotContain("Nao Vai Ao Log", cpf, "nao-vai-ao-log");
		// The name sent is never used as a path
		assertThat(Files.exists(Path.of("..", "x-arquivo-que-nao-vai-ao-log.csv"))).isFalse();
	}

	@Test
	@DisplayName("I-12: Dado uma importação parada no meio, quando outra roda inteira, então cada uma grava só os seus")
	void twoImportsAtTheSameTimeDoNotMix() throws Exception {
		// Arrange
		Map<String, String> slow = line(TestCpf.next());
		slow.put("Nome", "Doador Lento");
		Map<String, String> fast = line(TestCpf.next());
		fast.put("Nome", "Doador Rapido");
		CountDownLatch slowStarted = new CountDownLatch(1);
		CountDownLatch fastDone = new CountDownLatch(1);
		doAnswer(invocation -> {
			slowStarted.countDown();
			assertThat(fastDone.await(20, TimeUnit.SECONDS)).isTrue();
			return invocation.callRealMethod();
		}).when(spiedService).newEntity(argThat(dto -> dto != null && "Doador Lento".equals(dto.name())));

		// Act
		CompletableFuture<ResultActions> first = CompletableFuture.supplyAsync(() -> {
			try {
				return upload(file(slow));
			} catch (Exception e) {
				throw new IllegalStateException(e);
			}
		});
		assertThat(slowStarted.await(20, TimeUnit.SECONDS)).isTrue();
		ResultActions second = upload(file(fast));
		fastDone.countDown();

		// Assert
		assertImported(second, 1, 0);
		assertImported(first.get(30, TimeUnit.SECONDS), 1, 0);
		assertThat(stored()).extracting(DonorExportDTO::name, DonorExportDTO::cpf).containsExactlyInAnyOrder(
				org.assertj.core.api.Assertions.tuple("Doador Lento", slow.get("CPF")),
				org.assertj.core.api.Assertions.tuple("Doador Rapido", fast.get("CPF")));
	}
}
