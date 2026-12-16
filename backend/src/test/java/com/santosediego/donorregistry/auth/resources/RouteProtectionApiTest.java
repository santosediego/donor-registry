package com.santosediego.donorregistry.auth.resources;

import static com.santosediego.donorregistry.support.ErrorAssertions.assertStandardError;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.jayway.jsonpath.JsonPath;
import com.santosediego.donorregistry.support.LoginApiTestSupport;

import jakarta.servlet.http.Cookie;

/**
 * Deny by default: every route outside the public list needs a logged in session, and the answer
 * to a missing login is always the same. MockMvc has no cookie store, so "the cookie" is the
 * MockHttpSession; the real cookie is checked in LoginServerTest.
 */
@Import(RouteProtectionApiTest.NewRouteConfig.class)
class RouteProtectionApiTest extends LoginApiTestSupport {

	private static final String UNAUTHORIZED = "Não autorizado";
	private static final String MESSAGE = "Autenticação necessária.";

	@TestConfiguration(proxyBeanMethods = false)
	static class NewRouteConfig {

		@Bean
		NewRoute newRoute() {
			return new NewRoute();
		}
	}

	// A route added later by a developer who configured nothing in security
	@TestComponent
	@RestController
	static class NewRoute {

		@GetMapping("/test-only/new-route")
		String hello() {
			return "hello";
		}
	}

	// csrf() so that the 401 is what is being tested, not the missing token
	private ResultActions call(String method, String path, MockHttpSession session) throws Exception {
		MockHttpServletRequestBuilder builder = switch (method) {
			case "GET" -> MockMvcRequestBuilders.get(path);
			case "POST" -> post(path).contentType(MediaType.APPLICATION_JSON).content("{}");
			case "PUT" -> put(path).contentType(MediaType.APPLICATION_JSON).content("{}");
			default -> delete(path);
		};
		builder.with(csrf().asHeader());
		if (session != null) {
			builder.session(session);
		}
		return mockMvc.perform(builder);
	}

	@ParameterizedTest(name = "{0} {1}")
	@CsvSource({ "GET,/donors", "GET,/donors/1", "POST,/donors", "PUT,/donors/1", "DELETE,/donors/1" })
	@DisplayName("P-1: Dado uma rota de doador, quando chamada sem login, então responde 401 no formato do projeto, sem detalhes")
	void protectedRouteWithoutLoginIs401(String method, String path) throws Exception {
		// Arrange
		Instant before = Instant.now();

		// Act
		ResultActions result = call(method, path, null);

		// Assert
		assertStandardError(result, 401, UNAUTHORIZED, MESSAGE, path, before, Instant.now());
	}

	@Test
	@DisplayName("P-1: Dado sem sessão, sessão vencida e sessão encerrada, quando chamam uma rota protegida, então a resposta é a mesma")
	void theAnswerDoesNotTellWhy() throws Exception {
		// Arrange
		MockHttpSession expired = loggedInSession();
		CLOCK.advance(Duration.ofMinutes(31));
		MockHttpSession ended = loggedInSession();
		mockMvc.perform(post("/auth/logout").session(ended));
		List<String> answers = new ArrayList<>();

		// Act
		for (MockHttpSession session : new MockHttpSession[] { null, expired, ended }) {
			var response = call("GET", "/donors", session).andReturn().getResponse();
			answers.add(response.getStatus() + JsonPath.<String>read(response.getContentAsString(), "$.error")
					+ JsonPath.<String>read(response.getContentAsString(), "$.message"));
		}
		var invalidCookie = mockMvc.perform(MockMvcRequestBuilders.get("/donors").cookie(new Cookie("donor_registry_session", "invalid")))
				.andReturn().getResponse();
		answers.add(invalidCookie.getStatus() + JsonPath.<String>read(invalidCookie.getContentAsString(), "$.error")
				+ JsonPath.<String>read(invalidCookie.getContentAsString(), "$.message"));

		// Assert
		assertThat(answers).hasSize(4).containsOnly("401" + UNAUTHORIZED + MESSAGE);
	}

	@Test
	@DisplayName("P-3: Dado um login certo, quando faz logout, então a mesma sessão recebe 401 numa rota real")
	void sessionIsUselessAfterLogout() throws Exception {
		// Arrange
		MockHttpSession session = loggedInSession();
		int before = call("GET", "/donors", session).andReturn().getResponse().getStatus();

		// Act
		mockMvc.perform(post("/auth/logout").session(session));

		// Assert
		assertThat(before).isEqualTo(200);
		call("GET", "/donors", session).andExpect(status().isUnauthorized());
	}

	@Test
	@DisplayName("P-4: Dado uma sessão parada por 30 minutos, quando chega um pedido a uma rota protegida, então recebe 401")
	void idleSessionIsRefused() throws Exception {
		// Arrange
		MockHttpSession session = loggedInSession();
		CLOCK.advance(Duration.ofMinutes(30));

		// Act
		ResultActions result = call("GET", "/donors", session);

		// Assert
		result.andExpect(status().isUnauthorized());
	}

	@Test
	@DisplayName("P-4: Dado uma sessão sempre em uso, quando completa 8 horas, então o próximo pedido recebe 401")
	void sessionOfEightHoursIsRefused() throws Exception {
		// Arrange
		MockHttpSession session = loggedInSession();
		for (int i = 0; i < 23; i++) {
			CLOCK.advance(Duration.ofMinutes(20));
			call("GET", "/donors", session).andExpect(status().isOk());
		}
		CLOCK.advance(Duration.ofMinutes(20));

		// Act
		ResultActions result = call("GET", "/donors", session);

		// Assert
		result.andExpect(status().isUnauthorized());
	}

	@Test
	@DisplayName("P-2: Dado o login de verdade, quando chama uma rota protegida, então funciona")
	void realLoginOpensTheProtectedRoutes() throws Exception {
		// Arrange
		MockHttpSession session = loggedInSession();

		// Act
		ResultActions result = call("GET", "/donors", session);

		// Assert
		result.andExpect(status().isOk());
	}

	@Test
	@DisplayName("P-6: Dado uma rota nova sem nenhuma configuração de segurança, quando chamada sem login, então nasce protegida")
	void aNewRouteIsBornProtected() throws Exception {
		// Arrange
		MockHttpSession session = loggedInSession();

		// Act
		ResultActions withoutLogin = call("GET", "/test-only/new-route", null);
		ResultActions withLogin = call("GET", "/test-only/new-route", session);

		// Assert
		withoutLogin.andExpect(status().isUnauthorized());
		withLogin.andExpect(status().isOk());
	}

	@Test
	@DisplayName("P-8: Dado o 401, quando chega ao navegador, então é JSON, sem WWW-Authenticate e sem redirecionamento")
	void the401HasNoBrowserDialogOrRedirect() throws Exception {
		// Arrange
		String route = "/donors";

		// Act
		var response = call("GET", route, null).andReturn().getResponse();

		// Assert
		assertThat(response.getStatus()).isEqualTo(401);
		assertThat(response.getContentType()).startsWith("application/json");
		assertThat(response.getHeader("WWW-Authenticate")).isNull();
		assertThat(response.getHeader("Location")).isNull();
		assertThat(response.getRedirectedUrl()).isNull();
	}
}
