package com.santosediego.donorregistry.backup;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import com.santosediego.donorregistry.auth.repositories.UserAccountRepository;
import com.santosediego.donorregistry.auth.services.SetupCodeFile;
import com.santosediego.donorregistry.auth.services.SetupCodeVerifier;
import com.santosediego.donorregistry.donor.repositories.DonorRepository;

import tools.jackson.databind.json.JsonMapper;

/** GET /setup/status: the canRestore hint for the first use screen. */
class BackupStatusApiTest extends BackupApiTestSupport {

	@Autowired
	BackupStatusApiTest(MockMvc mockMvc, SetupCodeVerifier verifier, UserAccountRepository accounts,
			SetupCodeFile codeFile, JsonMapper jsonMapper, JdbcTemplate jdbc, DonorRepository donors) {
		super(mockMvc, verifier, accounts, codeFile, jsonMapper, jdbc, donors);
	}

	@Test
	@DisplayName("Dado uma instalação limpa, quando consulta o status, então a restauração pode ser oferecida")
	void canRestoreOnACleanInstallation() throws Exception {
		mockMvc.perform(get("/setup/status")).andExpect(status().isOk()).andExpect(jsonPath("$.setupRequired").value(true))
				.andExpect(jsonPath("$.canRestore").value(true));
	}

	@Test
	@DisplayName("Dado um sistema com administrador, quando consulta o status, então a restauração não é oferecida")
	void cannotRestoreWhenThereIsAnAdministrator() throws Exception {
		// Arrange
		createRealAdministrator();

		// Act and Assert
		mockMvc.perform(get("/setup/status")).andExpect(jsonPath("$.setupRequired").value(false))
				.andExpect(jsonPath("$.canRestore").value(false));
	}

	@Test
	@DisplayName("Dado um sistema sem administrador mas com doadores, quando consulta o status, então a restauração não é oferecida")
	void cannotRestoreWhenThereAreDonors() throws Exception {
		// Arrange
		populate();

		// Act and Assert
		mockMvc.perform(get("/setup/status")).andExpect(jsonPath("$.setupRequired").value(true))
				.andExpect(jsonPath("$.canRestore").value(false));
	}
}
