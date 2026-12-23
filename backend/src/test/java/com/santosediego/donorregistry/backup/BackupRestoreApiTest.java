package com.santosediego.donorregistry.backup;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import com.santosediego.donorregistry.auth.repositories.UserAccountRepository;
import com.santosediego.donorregistry.auth.services.SetupCodeFile;
import com.santosediego.donorregistry.auth.services.SetupCodeVerifier;
import com.santosediego.donorregistry.donor.repositories.DonorRepository;
import com.santosediego.donorregistry.support.DonorRequests;
import com.santosediego.donorregistry.support.LoggedInAdministrator;
import com.santosediego.donorregistry.support.TestCpf;

import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/** POST /setup/restore through MockMvc: the real application, a real H2 and the real Argon2. */
class BackupRestoreApiTest extends BackupApiTestSupport {

	@Autowired
	BackupRestoreApiTest(MockMvc mockMvc, SetupCodeVerifier verifier, UserAccountRepository accounts,
			SetupCodeFile codeFile, JsonMapper jsonMapper, JdbcTemplate jdbc, DonorRepository donors) {
		super(mockMvc, verifier, accounts, codeFile, jsonMapper, jdbc, donors);
	}

	private ResultActions restore(String typedCode, String password, byte[] file) throws Exception {
		return mockMvc.perform(restoreRequest(typedCode, BackupFiles.frame(password, file)));
	}

	private static org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder restoreRequest(
			String typedCode, byte[] body) {
		var request = post("/setup/restore").contentType(MediaType.APPLICATION_OCTET_STREAM).content(body);
		return typedCode == null ? request : request.header("X-Setup-Code", typedCode);
	}

	/** A system with an administrator, two donors, settings and a logo, exported and then emptied. */
	private byte[] exportThenStartOver() throws Exception {
		createRealAdministrator();
		populate();
		byte[] file = exportedFile(PASSWORD);
		startNewInstallation();
		return file;
	}

	private void assertNothingWasRestored() {
		assertThat(accounts.count()).as("administrators").isZero();
		assertThat(donors.count()).as("donors").isZero();
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM tb_entity_settings WHERE name IS NOT NULL", Integer.class))
				.as("settings with a name").isZero();
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM tb_entity_logo WHERE content IS NOT NULL", Integer.class))
				.as("logos").isZero();
	}

	private List<Map<String, Object>> snapshotOfEverything() {
		List<Map<String, Object>> rows = new ArrayList<>();
		rows.addAll(jdbc.queryForList("SELECT username, password_hash, recovery_code_hash, created_at, updated_at "
				+ "FROM tb_user_account"));
		rows.addAll(jdbc.queryForList("SELECT name, phone, email, created_at, updated_at FROM tb_entity_settings"));
		rows.addAll(jdbc.queryForList("SELECT content, content_type FROM tb_entity_logo"));
		rows.addAll(jdbc.queryForList("SELECT name, cpf, rg, birth_date, gender, marital_status, blood_type, phone, "
				+ "weight, created_at, updated_at FROM tb_donor ORDER BY cpf"));
		rows.addAll(jdbc.queryForList("SELECT d.cpf, a.street, a.street_number, a.complement, a.neighborhood, "
				+ "a.zip_code, a.city, a.state FROM tb_address a JOIN tb_donor d ON d.id = a.donor_id ORDER BY d.cpf"));
		// byte[] is compared by identity: the logo goes as text
		rows.forEach(row -> row.replaceAll((column, value) -> value instanceof byte[] bytes
				? java.util.HexFormat.of().formatHex(bytes) : value));
		return rows;
	}

	@Test
	@DisplayName("B-1: Dado um backup de um sistema completo, quando restaura numa instalação nova, então os dados, o logo e o login voltam idênticos e um doador novo é criado")
	void restoresEverythingIdentical() throws Exception {
		// Arrange
		String adminPassword = createRealAdministrator();
		populate();
		List<Map<String, Object>> before = snapshotOfEverything();
		byte[] file = exportedFile(PASSWORD);
		startNewInstallation();

		// Act
		restore(code, PASSWORD, file).andExpect(status().isOk()).andExpect(jsonPath("$.donors").value(2))
				.andExpect(jsonPath("$.withAddress").value(1));

		// Assert
		assertThat(snapshotOfEverything()).isEqualTo(before);
		assertThat(before).as("the snapshot has the logo bytes").anyMatch(row -> row.get("CONTENT") instanceof String hex
				&& hex.startsWith("89504e47"));
		postJson("/auth/login", json(Map.of("username", "diego", "password", adminPassword)))
				.andExpect(status().isNoContent());
		Map<String, Object> newDonor = new java.util.LinkedHashMap<>(DonorRequests.minimalBody());
		newDonor.put("cpf", TestCpf.next());
		mockMvc.perform(post("/donors").with(LoggedInAdministrator.loggedIn()).with(csrf().asHeader())
				.contentType(MediaType.APPLICATION_JSON).content(json(newDonor))).andExpect(status().isCreated());
		mockMvc.perform(MockMvcRequestBuilders.get("/setup/status")).andExpect(jsonPath("$.setupRequired").value(false));
	}

	@Test
	@DisplayName("B-5: Dado um sistema que já tem administrador, quando restaura, então responde 404 e nada muda")
	void refusesWhenAnAdministratorExists() throws Exception {
		// Arrange
		createRealAdministrator();
		populate();
		byte[] file = exportedFile(PASSWORD);
		loadTheCode();
		List<Map<String, Object>> before = snapshotOfEverything();

		// Act
		restore(code, PASSWORD, file).andExpect(status().isNotFound());

		// Assert
		assertThat(snapshotOfEverything()).isEqualTo(before);
	}

	@ParameterizedTest(name = "{0}")
	@CsvSource({ "sem o código", "com o código errado" })
	@DisplayName("B-5: Dado um pedido sem o código de primeiro uso ou com ele errado, quando restaura, então recusa sem ler o corpo e conta a tentativa")
	void wrongOrMissingCodeIsRefusedWithoutReadingTheBody(String description) throws Exception {
		// Arrange
		byte[] file = exportThenStartOver();
		boolean missing = description.startsWith("sem");
		MockHttpServletRequest[] seen = new MockHttpServletRequest[1];
		RequestPostProcessor watch = request -> {
			seen[0] = spy(request);
			return seen[0];
		};

		// Act
		ResultActions result = mockMvc.perform(restoreRequest(missing ? null : wrongCode(), BackupFiles.frame(PASSWORD, file))
				.with(watch));

		// Assert
		result.andExpect(status().isForbidden()).andExpect(jsonPath("$.attemptsLeft").value(4));
		org.mockito.Mockito.verify(seen[0], never()).getInputStream();
		org.mockito.Mockito.verify(seen[0], never()).getReader();
		assertNothingWasRestored();
	}

	@Test
	@DisplayName("B-5: Dado um sistema sem administrador mas com doadores, quando restaura, então responde 409 sem ler o corpo")
	void refusesWhenThereAreDonors() throws Exception {
		// Arrange
		byte[] file = exportThenStartOver();
		populate();
		MockHttpServletRequest[] seen = new MockHttpServletRequest[1];

		// Act
		mockMvc.perform(restoreRequest(code, BackupFiles.frame(PASSWORD, file)).with(request -> {
			seen[0] = spy(request);
			return seen[0];
		})).andExpect(status().isConflict());

		// Assert
		org.mockito.Mockito.verify(seen[0], never()).getInputStream();
		assertThat(accounts.count()).isZero();
		assertThat(donors.count()).as("the donors that were already there").isEqualTo(2);
	}

	@ParameterizedTest(name = "{0}")
	@CsvSource({ "senha errada,400", "um byte do corpo alterado,400", "arquivo truncado,400", "arquivo que não é um backup,400",
			"parâmetros do Argon2 forjados,400", "versão mais nova,422" })
	@DisplayName("B-3/B-4: Dado um arquivo com defeito, quando restaura, então recusa e o sistema fica como estava")
	void badFilesAreRefusedAndNothingChanges(String description, int expected) throws Exception {
		// Arrange
		byte[] file = exportThenStartOver();
		String password = PASSWORD;
		byte[] given = file.clone();
		switch (description) {
		case "senha errada" -> password = "outra senha do backup de teste";
		case "um byte do corpo alterado" -> given[60] ^= 0x01;
		case "arquivo truncado" -> given = Arrays.copyOf(file, file.length - 5);
		case "arquivo que não é um backup" -> given = "isto nao e um backup, e um texto comprido o bastante para ter um cabecalho"
				.getBytes(StandardCharsets.UTF_8);
		case "parâmetros do Argon2 forjados" -> ByteBuffer.wrap(given).putInt(12, 0x7FFFFFFF);
		case "versão mais nova" -> ByteBuffer.wrap(given).putShort(8, (short) 2);
		default -> throw new IllegalArgumentException(description);
		}

		// Act
		MockHttpServletResponse response = restore(code, password, given).andExpect(status().is(expected)).andReturn()
				.getResponse();

		// Assert
		assertThat(response.getContentAsString(StandardCharsets.UTF_8)).doesNotContain(PASSWORD).doesNotContain("diego");
		assertNothingWasRestored();
	}

	@ParameterizedTest(name = "{0}")
	@CsvSource({ "tamanho declarado maior que o corpo", "senha de mais de 1 KiB", "corpo vazio" })
	@DisplayName("Dado um quadro malformado, quando restaura, então responde 400 e nada muda")
	void malformedFrameIsRefused(String description) throws Exception {
		// Arrange
		byte[] file = exportThenStartOver();
		byte[] body = switch (description) {
		case "tamanho declarado maior que o corpo" -> ByteBuffer.allocate(2 + 5).putShort((short) 40).put("curta".getBytes()).array();
		case "senha de mais de 1 KiB" -> BackupFiles.frame("x".repeat(1025), file);
		default -> new byte[0];
		};

		// Act
		mockMvc.perform(restoreRequest(code, body)).andExpect(status().isBadRequest());

		// Assert
		assertNothingWasRestored();
	}

	@Test
	@DisplayName("B-6: Dado um doador inválido depois do primeiro bloco de 500, quando restaura, então nada fica gravado")
	void aFailureAfterTheFirstBlockLeavesNothing() throws Exception {
		// Arrange
		byte[] file = exportThenStartOver();
		List<String> cpfs = new ArrayList<>();
		for (int i = 0; i < 600; i++) {
			cpfs.add(i == 519 ? "123" : TestCpf.next());
		}
		byte[] broken = BackupFiles.seal(BackupFiles.withDonors(BackupFiles.open(file, PASSWORD), cpfs), PASSWORD);

		// Act
		restore(code, PASSWORD, broken).andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.errors[0].message").value(org.hamcrest.Matchers.startsWith("doador 520:")));

		// Assert
		assertNothingWasRestored();
	}

	@ParameterizedTest(name = "{0}")
	@CsvSource({ "CPF repetido no arquivo,CPF repetido", "UF inválida,UF" })
	@DisplayName("B-7: Dado dados que as regras do sistema recusam, quando restaura, então responde 422 sem o valor e nada muda")
	void systemRulesApplyOnRestore(String description, String expectedText) throws Exception {
		// Arrange
		byte[] file = exportThenStartOver();
		ObjectNode content = BackupFiles.open(file, PASSWORD);
		String cpf = TestCpf.next();
		if (description.startsWith("CPF")) {
			BackupFiles.withDonors(content, List.of(cpf, cpf));
		} else {
			BackupFiles.withDonors(content, List.of(cpf));
			ObjectNode donor = (ObjectNode) content.get("donors").get(0);
			ObjectNode newAddress = donor.putObject("address");
			newAddress.put("street", "Rua Um").put("number", "10").putNull("complement").put("neighborhood", "Jardim")
					.put("zipCode", "30140071").put("city", "Cidade").put("state", "mg");
			((ObjectNode) content.get("counts")).put("addresses", 1);
		}

		// Act
		String body = restore(code, PASSWORD, BackupFiles.seal(content, PASSWORD)).andExpect(status().isUnprocessableContent())
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

		// Assert
		assertThat(body).contains(expectedText).doesNotContain(cpf).doesNotContain("mg\"");
		assertNothingWasRestored();
	}

	@Test
	@DisplayName("B-3: Dado contagens do arquivo que não batem com o conteúdo, quando restaura, então responde 422 e nada muda")
	void countsMustMatchTheContent() throws Exception {
		// Arrange
		byte[] file = exportThenStartOver();
		ObjectNode content = BackupFiles.open(file, PASSWORD);
		((ObjectNode) content.get("counts")).put("donors", 99);

		// Act
		restore(code, PASSWORD, BackupFiles.seal(content, PASSWORD)).andExpect(status().isUnprocessableContent());

		// Assert
		assertNothingWasRestored();
	}

	@Test
	@DisplayName("Dado um backup feito com a senha em forma decomposta (e + U+0301), quando restaura com a forma composta (U+00E9), então restaura")
	void passwordIsNormalizedLikeTheExport() throws Exception {
		// Arrange
		String decomposed = "caf\u0065\u0301 da manha numero 1";
		String composed = "caf\u00E9 da manha numero 1";
		createRealAdministrator();
		populate();
		byte[] file = exportedFile(decomposed);
		startNewInstallation();

		// Act and Assert
		restore(code, composed, file).andExpect(status().isOk());
	}

	@Test
	@DisplayName("B-5: Dado a restauração e a criação do administrador ao mesmo tempo, quando as duas correm, então só uma vence")
	void onlyOneOfRestoreAndSetupWins() throws Exception {
		for (int round = 0; round < 3; round++) {
			// Arrange
			byte[] file = exportThenStartOver();
			java.util.concurrent.CountDownLatch go = new java.util.concurrent.CountDownLatch(1);
			java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newFixedThreadPool(2);
			try {
				var restoring = pool.submit(() -> {
					go.await();
					return restore(code, PASSWORD, file).andReturn().getResponse().getStatus();
				});
				var creating = pool.submit(() -> {
					go.await();
					return createAdmin(code, "outro", com.santosediego.donorregistry.support.TestPasswords.next()).andReturn().getResponse().getStatus();
				});

				// Act
				go.countDown();
				List<Integer> statuses = new ArrayList<>(List.of(restoring.get(), creating.get()));

				// Assert
				assertThat(statuses).as("round %d", round).containsAnyOf(200, 201).contains(404);
				assertThat(accounts.count()).isEqualTo(1);
			} finally {
				pool.shutdownNow();
			}
		}
	}

}
