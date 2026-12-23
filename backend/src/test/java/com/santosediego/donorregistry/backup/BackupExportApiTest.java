package com.santosediego.donorregistry.backup;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;

import com.santosediego.donorregistry.auth.repositories.UserAccountRepository;
import com.santosediego.donorregistry.auth.services.SetupCodeFile;
import com.santosediego.donorregistry.auth.services.SetupCodeVerifier;
import com.santosediego.donorregistry.donor.repositories.DonorRepository;
import com.santosediego.donorregistry.support.LoggedInAdministrator;

import tools.jackson.databind.json.JsonMapper;

/** POST /backup/export. */
@ExtendWith(OutputCaptureExtension.class)
class BackupExportApiTest extends BackupApiTestSupport {

	@Autowired
	BackupExportApiTest(MockMvc mockMvc, SetupCodeVerifier verifier, UserAccountRepository accounts,
			SetupCodeFile codeFile, JsonMapper jsonMapper, JdbcTemplate jdbc, DonorRepository donors) {
		super(mockMvc, verifier, accounts, codeFile, jsonMapper, jdbc, donors);
	}

	@ParameterizedTest(name = "{0}")
	@CsvSource({ "sem login,401", "sem o token CSRF,403" })
	@DisplayName("B-8: Dado um pedido sem login ou sem token, quando exporta, então responde 401 ou 403")
	void needsLoginAndToken(String description, int expected) throws Exception {
		// Arrange
		String body = json(Map.of("password", PASSWORD, "confirmation", PASSWORD));
		var request = post("/backup/export").contentType(MediaType.APPLICATION_JSON).content(body);
		request = description.startsWith("sem login") ? request.with(csrf().asHeader())
				: request.with(LoggedInAdministrator.loggedIn());

		// Act and Assert
		mockMvc.perform(request).andExpect(status().is(expected));
	}

	@ParameterizedTest(name = "{0}")
	@CsvSource({ "senha curta,curta,curta,password", "confirmação diferente,senha do backup de teste,outra senha do backup,confirmation",
			"senha vazia,'','',password" })
	@DisplayName("B-8: Dado uma senha ausente, curta ou diferente da confirmação, quando exporta, então responde 400 sem repetir a senha")
	void rejectsBadPasswords(String description, String password, String confirmation, String field) throws Exception {
		// Arrange
		createRealAdministrator();

		// Act
		MockHttpServletResponse response = export(password, confirmation).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[?(@.fieldName == '" + field + "')]").isNotEmpty()).andReturn().getResponse();

		// Assert
		if (!password.isEmpty()) {
			assertThat(response.getContentAsString()).doesNotContain(password);
		}
	}

	@Test
	@DisplayName("B-2: Dado um sistema com dados, quando exporta, então o arquivo não tem texto legível e a senha não aparece em log nem na resposta")
	void fileHasNoReadableTextAndThePasswordIsNotLogged(CapturedOutput output) throws Exception {
		// Arrange
		createRealAdministrator();
		Map<String, String> cpfs = populate();
		String donorName = jdbc.queryForObject("SELECT name FROM tb_donor WHERE cpf = ?", String.class, cpfs.get("withAddress"));

		// Act
		MockHttpServletResponse response = export(PASSWORD, PASSWORD).andExpect(status().isOk()).andReturn().getResponse();
		byte[] file = response.getContentAsByteArray();

		// Assert
		assertThat(response.getContentType()).isEqualTo(MediaType.APPLICATION_OCTET_STREAM_VALUE);
		assertThat(response.getHeader(HttpHeaders.CONTENT_DISPOSITION)).matches("attachment; filename=\"backup-\\d{4}-\\d{2}-\\d{2}\\.drbak\"");
		assertThat(response.getHeader(HttpHeaders.CACHE_CONTROL)).contains("no-store");
		assertThat(response.getContentLength()).isEqualTo(file.length);
		assertThat(List.of(donorName, cpfs.get("withAddress"), cpfs.get("withoutAddress"), "Fundacao Ficticia Exemplo",
				"contato@exemplo.invalid", "Belo Horizonte", "diego", "argon2", "formatVersion", "donors"))
				.allSatisfy(text -> assertThat(contains(file, text)).as("the file contains '%s'", text).isFalse());
		assertThat(contains(file, "DRBACKUP")).as("control: the search does find the one text that is there").isTrue();
		assertThat(output.getAll()).contains("Backup exported (donors=2, addresses=1").doesNotContain(PASSWORD);
		assertThat(response.getContentAsString()).doesNotContain(PASSWORD);
	}
}
