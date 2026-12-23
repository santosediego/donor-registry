package com.santosediego.donorregistry.donor.resources;

import static com.santosediego.donorregistry.support.CsvFiles.BOM;
import static com.santosediego.donorregistry.support.CsvFiles.HEADER_LINE;
import static com.santosediego.donorregistry.support.CsvFiles.donorLines;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.apache.commons.csv.CSVRecord;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;

import com.santosediego.donorregistry.donor.entities.Address;
import com.santosediego.donorregistry.donor.entities.Donor;
import com.santosediego.donorregistry.donor.repositories.DonorRepository;
import com.santosediego.donorregistry.donor.services.DonorCsvExportService;
import com.santosediego.donorregistry.support.ApiTestSupport;
import com.santosediego.donorregistry.support.TestCpf;

import jakarta.persistence.EntityManagerFactory;
import tools.jackson.databind.json.JsonMapper;

/**
 * GET /donors/export. Its own H2 without the seed donors (Liquibase context "prod"), so each test
 * knows every line of the file. Hibernate statistics on, to count the queries.
 */
@SpringBootTest(properties = {
		"spring.datasource.url=jdbc:h2:mem:donor_registry_export_test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
		"spring.liquibase.contexts=prod",
		"spring.jpa.properties.hibernate.generate_statistics=true",
		"logging.level.org.hibernate.engine.internal.StatisticalLoggingSessionEventListener=WARN" })
class DonorExportApiTest extends ApiTestSupport {

	@MockitoSpyBean
	private DonorRepository spiedRepository;

	@Autowired
	private DonorCsvExportService service;

	@Autowired
	private EntityManagerFactory entityManagerFactory;

	@Autowired
	DonorExportApiTest(MockMvc mockMvc, DonorRepository repository, JsonMapper jsonMapper) {
		super(mockMvc, repository, jsonMapper);
	}

	private MockHttpServletResponse export() throws Exception {
		return mockMvc.perform(get("/donors/export")).andReturn().getResponse();
	}

	private String exportedFile() throws Exception {
		return export().getContentAsString(StandardCharsets.UTF_8);
	}

	private List<Donor> saveDonors(int howMany) {
		List<Donor> donors = new ArrayList<>();
		for (int i = 1; i <= howMany; i++) {
			// Names go down while ids go up, so an order by name would be noticed
			donors.add(newDonor(TestCpf.next(), "Doador " + (10_000 - i)));
		}
		return repository.saveAll(donors);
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
	@DisplayName("Dado nenhum doador, quando exporta, então o arquivo tem só o BOM e o cabeçalho (e export não é lido como id)")
	void emptyDatabaseGivesOnlyTheHeader() throws Exception {
		// Act
		MockHttpServletResponse response = export();

		// Assert
		assertThat(response.getStatus()).isEqualTo(200);
		assertThat(response.getContentAsByteArray()).isEqualTo((BOM + HEADER_LINE).getBytes(StandardCharsets.UTF_8));
	}

	@Test
	@DisplayName("Dado um doador completo e um só com o obrigatório, quando exporta, então cada coluna sai formatada e o ausente sai vazio")
	void writesEveryColumnFormattedAndMissingValuesEmpty() throws Exception {
		// Arrange
		Donor full = newDonor("00000007447", "Fox Mulder");
		full.setRg("00.111.222");
		full.setBirthDate(LocalDate.of(1961, 10, 3));
		full.setBloodType("FO-");
		full.setWeight(new java.math.BigDecimal("70.5"));
		full.setMaritalStatus("UNI");
		full.setPhone("34999990000");
		full.setAddress(address("Rua Um", "10", "Fundos"));
		repository.save(full);
		Donor minimal = newDonor("00000170275", "Dana Scully");
		minimal.setGender("F");
		minimal.setPhone("3432220000");
		repository.save(minimal);

		// Act
		MockHttpServletResponse response = export();

		// Assert
		assertThat(response.getContentType()).isEqualTo("text/csv; charset=UTF-8");
		assertThat(response.getHeader(HttpHeaders.CONTENT_DISPOSITION))
				.isEqualTo("attachment; filename=\"doadores-" + LocalDate.now() + ".csv\"");
		assertThat(response.getHeader("X-Content-Type-Options")).isEqualTo("nosniff");
		assertThat(response.getHeader(HttpHeaders.CACHE_CONTROL)).contains("no-store");
		assertThat(response.getContentAsString(StandardCharsets.UTF_8)).isEqualTo(BOM + HEADER_LINE
				+ "\"Fox Mulder\";\"000.000.074-47\";\"00.111.222\";\"03/10/1961\";\"Masculino\";\"Falso O-\";"
				+ "\"70,5\";\"União estável\";\"(34) 99999-0000\";\"Rua Um\";\"10\";\"Fundos\";\"Jardim\";"
				+ "\"01310-100\";\"São Paulo\";\"SP\"\r\n"
				+ "\"Dana Scully\";\"000.001.702-75\";\"\";\"10/03/1985\";\"Feminino\";\"\";\"\";\"\";"
				+ "\"(34) 3222-0000\";\"\";\"\";\"\";\"\";\"\";\"\";\"\"\r\n");
	}

	@Test
	@DisplayName("Dado acento, ponto e vírgula, aspas, quebra de linha e fórmulas, quando lê o arquivo com um parser, então nada se perde")
	void specialCharactersAndFormulasSurviveTheRoundTrip() throws Exception {
		// Arrange
		Donor donor = newDonor("00000007447", "João \"Zé\"; da Conceição");
		donor.setRg("'=abc");
		donor.setAddress(address("=HYPERLINK(\"http://exemplo.invalid\")", "-1", "linha 1\r\nlinha 2; fundos"));
		repository.save(donor);

		// Act
		List<CSVRecord> lines = donorLines(exportedFile());

		// Assert
		assertThat(lines).hasSize(1);
		CSVRecord line = lines.getFirst();
		assertThat(line.get("Nome")).isEqualTo("João \"Zé\"; da Conceição");
		assertThat(line.get("Complemento")).isEqualTo("linha 1\r\nlinha 2; fundos");
		assertThat(line.get("RG")).isEqualTo("''=abc");
		assertThat(line.get("Logradouro")).isEqualTo("'=HYPERLINK(\"http://exemplo.invalid\")");
		assertThat(line.get("Número")).isEqualTo("'-1");
	}

	@Test
	@DisplayName("Dado 1001 doadores (três páginas), quando exporta, então saem todos uma vez, na ordem do id, com 3 consultas")
	void readsEveryDonorOnceInPages() throws Exception {
		// Arrange
		List<Donor> saved = saveDonors(1001);
		Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
		statistics.clear();

		// Act
		String file = exportedFile();
		long queries = statistics.getPrepareStatementCount();

		// Assert
		assertThat(donorLines(file)).extracting(line -> line.get("Nome"))
				.containsExactlyElementsOf(saved.stream().map(Donor::getName).toList());
		assertThat(queries).isEqualTo(3);
	}

	@Test
	@DisplayName("Dado uma exportação parada no meio, quando outra roda inteira, então os dois arquivos saem iguais ao normal")
	void twoExportsAtTheSameTimeDoNotMix() throws Exception {
		// Arrange
		saveDonors(501);
		String expected = exportedFile();
		CountDownLatch firstPageWritten = new CountDownLatch(1);
		CountDownLatch otherExportDone = new CountDownLatch(1);
		ByteArrayOutputStream slowFile = new ByteArrayOutputStream();
		// Stops the first export after its first write, with a page still to be read
		OutputStream slow = new OutputStream() {
			@Override
			public void write(int b) {
				write(new byte[] { (byte) b }, 0, 1);
			}

			@Override
			public void write(byte[] bytes, int offset, int length) {
				slowFile.write(bytes, offset, length);
				firstPageWritten.countDown();
				await(otherExportDone);
			}
		};
		ByteArrayOutputStream fastFile = new ByteArrayOutputStream();

		// Act
		CompletableFuture<Void> first = CompletableFuture.runAsync(() -> service.export(() -> slow));
		await(firstPageWritten);
		service.export(() -> fastFile);
		otherExportDone.countDown();
		first.get(30, TimeUnit.SECONDS);

		// Assert
		assertThat(slowFile.toString(StandardCharsets.UTF_8)).isEqualTo(expected);
		assertThat(fastFile.toString(StandardCharsets.UTF_8)).isEqualTo(expected);
	}

	@Test
	@DisplayName("Dado uma exportação, quando termina, então nenhum arquivo com os dados ficou na pasta do projeto nem na temporária")
	void leavesNoFileOnDisk() throws Exception {
		// Arrange
		String marker = "Marcador Sem Arquivo " + System.nanoTime();
		repository.save(newDonor("00000007447", marker));
		Instant start = Instant.now().minusSeconds(2);

		// Act
		String file = exportedFile();

		// Assert
		assertThat(file).contains(marker);
		assertThat(filesContaining(marker, start, Path.of("").toAbsolutePath())).isEmpty();
		assertThat(filesContaining(marker, start, Path.of(System.getProperty("java.io.tmpdir")))).isEmpty();
	}

	@Test
	@ExtendWith(OutputCaptureExtension.class)
	@DisplayName("Dado uma exportação, quando olha o log, então há só a quantidade e nenhum dado pessoal")
	void logsOnlyTheCount(CapturedOutput output) throws Exception {
		// Arrange
		Donor donor = newDonor("00000007447", "Nome Que Nao Vai Ao Log");
		donor.setPhone("34999990000");
		donor.setAddress(address("Rua Que Nao Vai Ao Log", "10", null));
		repository.save(donor);

		// Act
		exportedFile();

		// Assert
		assertThat(output.getAll()).contains("Donors exported (count=1)")
				.doesNotContain("Nao Vai Ao Log", "00000007447", "000.000.074-47", "34999990000", "99999-0000");
	}

	@Test
	@DisplayName("Dado o banco falhando na primeira página, quando exporta, então responde o erro 500 padrão, sem arquivo")
	void failureBeforeTheFirstPageIsANormalError() throws Exception {
		// Arrange
		doThrow(new DataAccessResourceFailureException("database down")).when(spiedRepository)
				.findExportPage(any(), any());

		// Act
		MockHttpServletResponse response = export();

		// Assert
		assertThat(response.getStatus()).isEqualTo(500);
		assertThat(response.getContentType()).startsWith("application/json");
		assertThat(response.getHeader(HttpHeaders.CONTENT_DISPOSITION)).isNull();
	}

	private static void await(CountDownLatch latch) {
		try {
			assertThat(latch.await(20, TimeUnit.SECONDS)).as("the other side arrived").isTrue();
		} catch (InterruptedException e) {
			throw new IllegalStateException(e);
		}
	}

	// Files written since "since" whose content has the marker. target/ is the build, not the application
	private static List<Path> filesContaining(String marker, Instant since, Path folder) throws IOException {
		List<Path> found = new ArrayList<>();
		Files.walkFileTree(folder, new SimpleFileVisitor<>() {
			@Override
			public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attributes) {
				return dir.endsWith("target") ? FileVisitResult.SKIP_SUBTREE : FileVisitResult.CONTINUE;
			}

			@Override
			public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) {
				if (attributes.isRegularFile() && attributes.size() < 5_000_000
						&& attributes.lastModifiedTime().toInstant().isAfter(since)) {
					try {
						if (new String(Files.readAllBytes(file), StandardCharsets.UTF_8).contains(marker)) {
							found.add(file);
						}
					} catch (IOException e) {
						// A file of another program in the temporary folder that cannot be read
					}
				}
				return FileVisitResult.CONTINUE;
			}

			@Override
			public FileVisitResult visitFileFailed(Path file, IOException e) {
				return FileVisitResult.CONTINUE;
			}
		});
		return found;
	}
}
