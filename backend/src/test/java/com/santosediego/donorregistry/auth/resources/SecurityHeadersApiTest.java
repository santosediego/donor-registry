package com.santosediego.donorregistry.auth.resources;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import com.santosediego.donorregistry.support.LoginApiTestSupport;

/** Security headers on the responses of the API. */
class SecurityHeadersApiTest extends LoginApiTestSupport {

	private void assertSecurityHeaders(MockHttpServletResponse response) {
		assertThat(response.getHeader("X-Content-Type-Options")).isEqualTo("nosniff");
		assertThat(response.getHeader("X-Frame-Options")).isEqualTo("DENY");
		assertThat(response.getHeader("Referrer-Policy")).isEqualTo("no-referrer");
		assertThat(response.getHeader("Content-Security-Policy")).isEqualTo("default-src 'none'; frame-ancestors 'none'");
	}

	@Test
	@DisplayName("H-1: Dado uma rota pública, quando responde, então traz os cabeçalhos de segurança combinados")
	void publicResponseHasTheSecurityHeaders() throws Exception {
		// Arrange
		String route = "/setup/status";

		// Act
		MockHttpServletResponse response = mockMvc.perform(MockMvcRequestBuilders.get(route)).andReturn().getResponse();

		// Assert
		assertThat(response.getStatus()).isEqualTo(200);
		assertSecurityHeaders(response);
	}

	@Test
	@DisplayName("H-1: Dado uma resposta autenticada com dados de doadores, quando responde, então traz no-store e os cabeçalhos de segurança")
	void authenticatedResponseIsNotStored() throws Exception {
		// Arrange
		MockHttpSession session = loggedInSession();

		// Act
		MockHttpServletResponse response = mockMvc.perform(MockMvcRequestBuilders.get("/donors").session(session))
				.andReturn().getResponse();

		// Assert
		assertThat(response.getStatus()).isEqualTo(200);
		assertThat(response.getHeader("Cache-Control")).contains("no-store");
		assertSecurityHeaders(response);
	}

	@Test
	@DisplayName("H-1: Dado um 401 e um 403 de CSRF, quando respondem, então também não podem ser guardados em cache")
	void errorsAreNotStoredEither() throws Exception {
		// Arrange
		MockHttpSession session = loggedInSession();

		// Act
		MockHttpServletResponse unauthorized = mockMvc.perform(MockMvcRequestBuilders.get("/donors")).andReturn()
				.getResponse();
		MockHttpServletResponse forbidden = mockMvc.perform(delete("/donors/1").session(session)).andReturn()
				.getResponse();

		// Assert
		assertThat(unauthorized.getStatus()).isEqualTo(401);
		assertThat(forbidden.getStatus()).isEqualTo(403);
		assertThat(unauthorized.getHeader("Cache-Control")).contains("no-store");
		assertThat(forbidden.getHeader("Cache-Control")).contains("no-store");
		assertSecurityHeaders(unauthorized);
	}

	@Test
	@DisplayName("H-1: Dado HTTP e HTTPS, quando responde, então só o HTTPS traz Strict-Transport-Security")
	void hstsOnlyOverHttps() throws Exception {
		// Arrange
		String route = "/setup/status";

		// Act
		MockHttpServletResponse overHttp = mockMvc.perform(MockMvcRequestBuilders.get(route)).andReturn().getResponse();
		MockHttpServletResponse overHttps = mockMvc.perform(MockMvcRequestBuilders.get(route).secure(true)).andReturn()
				.getResponse();

		// Assert
		assertThat(overHttp.getHeader("Strict-Transport-Security")).isNull();
		assertThat(overHttps.getHeader("Strict-Transport-Security")).startsWith("max-age=")
				.doesNotContain("includeSubDomains");
	}
}
