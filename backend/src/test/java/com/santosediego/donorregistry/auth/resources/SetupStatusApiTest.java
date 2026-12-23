package com.santosediego.donorregistry.auth.resources;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

import com.jayway.jsonpath.JsonPath;
import com.santosediego.donorregistry.auth.repositories.UserAccountRepository;
import com.santosediego.donorregistry.auth.services.PasswordHasher;
import com.santosediego.donorregistry.auth.services.SetupCodeCheck;
import com.santosediego.donorregistry.auth.services.SetupCodeFile;
import com.santosediego.donorregistry.auth.services.SetupCodeVerifier;
import com.santosediego.donorregistry.auth.services.UserAccountFactory;
import com.santosediego.donorregistry.support.FirstUseApiTestSupport;
import com.santosediego.donorregistry.support.TestPasswords;

import tools.jackson.databind.json.JsonMapper;

/** GET /setup/status: the only first use route that still answers once there is an administrator. */
class SetupStatusApiTest extends FirstUseApiTestSupport {

	@Autowired
	SetupStatusApiTest(MockMvc mockMvc, SetupCodeVerifier verifier, UserAccountRepository accounts,
			SetupCodeFile codeFile, JsonMapper jsonMapper) {
		super(mockMvc, verifier, accounts, codeFile, jsonMapper);
	}

	@Test
	@DisplayName("Dado que não há administrador, quando consulta o status, então diz que a configuração é necessária, e só isso")
	void saysSetupIsRequiredWhenThereIsNoAdministrator() throws Exception {
		// Arrange
		// (no administrator: the base class empties the table)

		// Act
		String body = mockMvc.perform(get(SETUP + "/status")).andExpect(status().isOk())
				.andExpect(jsonPath("$.setupRequired").value(true)).andReturn().getResponse().getContentAsString();

		// Assert
		assertThat(JsonPath.<Map<String, Object>>read(body, "$")).containsOnlyKeys("setupRequired", "canRestore");
	}

	@Test
	@DisplayName("Dado que já há administrador, quando consulta o status, então diz que a configuração não é necessária, e só isso")
	void saysSetupIsNotRequiredWhenThereIsAnAdministrator() throws Exception {
		// Arrange
		accounts.save(new UserAccountFactory(new PasswordHasher()).newAccount("admin.teste", TestPasswords.next()));

		// Act
		String body = mockMvc.perform(get(SETUP + "/status")).andExpect(status().isOk())
				.andExpect(jsonPath("$.setupRequired").value(false)).andReturn().getResponse().getContentAsString();

		// Assert
		assertThat(JsonPath.<Map<String, Object>>read(body, "$")).containsOnlyKeys("setupRequired", "canRestore");
	}

	@Test
	@DisplayName("Dado quatro códigos errados, quando consulta o status várias vezes, então o status não conta tentativa")
	void statusDoesNotCountAsAnAttempt() throws Exception {
		// Arrange
		for (int i = 0; i < 4; i++) {
			verify(wrongCode());
		}

		// Act
		for (int i = 0; i < 3; i++) {
			mockMvc.perform(get(SETUP + "/status")).andExpect(status().isOk());
		}

		// Assert: the next wrong code is the 5th, so it blocks (it would be the 8th if the status counted)
		verify(wrongCode()).andExpect(status().isTooManyRequests());
		assertThat(verifier.check(code)).isInstanceOf(SetupCodeCheck.Blocked.class);
	}
}
