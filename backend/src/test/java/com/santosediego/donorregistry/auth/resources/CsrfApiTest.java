package com.santosediego.donorregistry.auth.resources;

import static com.santosediego.donorregistry.support.ErrorAssertions.assertStandardError;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import com.santosediego.donorregistry.support.LoginApiTestSupport;

import jakarta.servlet.http.Cookie;

/**
 * CSRF with the token in a cookie (XSRF-TOKEN) sent back in the X-XSRF-TOKEN header. Here the
 * token is typed by hand, not added by csrf() of Spring Security Test, which would skip the check.
 */
class CsrfApiTest extends LoginApiTestSupport {

	private static final String TOKEN = "token-de-teste";

	private MockHttpServletRequestBuilder changing(String method, String path) {
		return switch (method) {
			case "POST" -> post(path).contentType(MediaType.APPLICATION_JSON).content("{}");
			case "PUT" -> put(path).contentType(MediaType.APPLICATION_JSON).content("{}");
			default -> delete(path);
		};
	}

	@ParameterizedTest(name = "{0} {1}")
	@CsvSource({ "POST,/donors", "PUT,/donors/999999", "DELETE,/donors/999999" })
	@DisplayName("C-1: Dado um usuário logado, quando altera dados sem o token, então 403 no formato do projeto; com o token, passa")
	void changingRoutesNeedTheToken(String method, String path) throws Exception {
		// Arrange
		MockHttpSession session = loggedInSession();
		Instant before = Instant.now();

		// Act
		var without = mockMvc.perform(changing(method, path).session(session));
		var with = mockMvc.perform(changing(method, path).session(session).cookie(new Cookie("XSRF-TOKEN", TOKEN))
				.header("X-XSRF-TOKEN", TOKEN));

		// Assert
		assertStandardError(without, 403, "Acesso negado",
				"Requisição recusada: token de segurança ausente ou inválido.", path, before, Instant.now());
		assertThat(with.andReturn().getResponse().getStatus()).isIn(400, 404);
	}

	@Test
	@DisplayName("C-1: Dado um usuário logado, quando faz GET sem token, então funciona (GET nunca exige token)")
	void getNeverNeedsTheToken() throws Exception {
		// Arrange
		MockHttpSession session = loggedInSession();

		// Act
		var result = mockMvc.perform(MockMvcRequestBuilders.get("/donors").session(session));

		// Assert
		result.andExpect(status().isOk());
	}

	@ParameterizedTest(name = "{0}")
	@CsvSource(delimiter = '|', value = { "sem cabeçalho| |token-de-teste", "cabeçalho diferente do cookie|outro-token|token-de-teste",
			"sem cookie|token-de-teste| " })
	@DisplayName("C-2: Dado um token que não bate com o cookie, quando altera dados, então 403")
	void tokenThatDoesNotMatchTheCookieIsRefused(String caso, String header, String cookie) throws Exception {
		// Arrange
		MockHttpSession session = loggedInSession();
		MockHttpServletRequestBuilder request = changing("DELETE", "/donors/999999").session(session);
		if (header != null) {
			request.header("X-XSRF-TOKEN", header);
		}
		if (cookie != null) {
			request.cookie(new Cookie("XSRF-TOKEN", cookie));
		}

		// Act
		var result = mockMvc.perform(request);

		// Assert
		result.andExpect(status().isForbidden());
	}

	@Test
	@DisplayName("C-4: Dado login, logout e primeiro uso, quando chamados sem token, então o token não é exigido")
	void thePublicRoutesAreOutsideCsrf() throws Exception {
		// Arrange
		List<String> routes = List.of("/auth/login", "/auth/logout", "/setup/code/verify", "/setup/admin");

		// Act and Assert
		for (String route : routes) {
			int status = mockMvc.perform(post(route).contentType(MediaType.APPLICATION_JSON).content("not json"))
					.andReturn().getResponse().getStatus();
			assertThat(status).as(route).isNotEqualTo(403);
		}
	}
}
