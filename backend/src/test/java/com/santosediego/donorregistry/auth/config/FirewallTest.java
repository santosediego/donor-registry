package com.santosediego.donorregistry.auth.config;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.net.URI;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** Locks a decision (see docs/PLANO.md): the strict firewall of Spring Security is not to be relaxed. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class FirewallTest {

	@Autowired
	private MockMvc mockMvc;

	@ParameterizedTest
	@ValueSource(strings = { "/donors/1;x=1", "//donors", "/donors/../donors/1", "/donors/%252e" })
	@DisplayName("Dado uma URL com truque de caminho, quando chega, então o firewall responde 400 antes do controller")
	void trickyPathsAreRejected(String path) throws Exception {
		// Arrange
		URI uri = URI.create(path.startsWith("//") ? "http://localhost" + path : path);

		// Act
		var result = mockMvc.perform(get(uri));

		// Assert
		result.andExpect(status().isBadRequest());
	}
}
