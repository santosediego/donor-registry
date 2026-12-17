package com.santosediego.donorregistry.auth.resources;

import static com.santosediego.donorregistry.support.ErrorAssertions.assertStandardError;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.nio.charset.StandardCharsets;
import java.time.Instant;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.santosediego.donorregistry.support.LoginApiTestSupport;

import jakarta.servlet.http.Cookie;

/**
 * The CSRF token is read only from the X-XSRF-TOKEN header. Until Part 12 the filter also looked for
 * a "_csrf" parameter (query string, form or multipart part), which made the server read a body
 * before it knew whether there was a login. The token is typed by hand, as in CsrfApiTest.
 */
class CsrfHeaderOnlyApiTest extends LoginApiTestSupport {

	private static final String TOKEN = "token-de-teste";

	private ResultActions send(String where, MockHttpSession session, boolean withHeader) throws Exception {
		Cookie cookie = new Cookie("XSRF-TOKEN", TOKEN);
		return switch (where) {
			case "query string" -> mockMvc.perform(headerIf(withHeader,
					delete("/donors/999999").queryParam("_csrf", TOKEN).session(session).cookie(cookie)));
			case "formulário" -> mockMvc.perform(headerIf(withHeader, post("/donors")
					.contentType(MediaType.APPLICATION_FORM_URLENCODED).param("_csrf", TOKEN).session(session)
					.cookie(cookie)));
			default -> mockMvc.perform(multipart("/donors/import")
					.file(new MockMultipartFile("file", "x.csv", "text/csv", "Nome\n".getBytes(StandardCharsets.UTF_8)))
					.param("_csrf", TOKEN).session(session).cookie(cookie)
					.with(request -> {
						if (withHeader) {
							request.addHeader("X-XSRF-TOKEN", TOKEN);
						}
						return request;
					}));
		};
	}

	private static MockHttpServletRequestBuilder headerIf(boolean withHeader, MockHttpServletRequestBuilder builder) {
		return withHeader ? builder.header("X-XSRF-TOKEN", TOKEN) : builder;
	}

	private static String pathOf(String where) {
		return switch (where) {
			case "query string" -> "/donors/999999";
			case "formulário" -> "/donors";
			default -> "/donors/import";
		};
	}

	@ParameterizedTest(name = "token em {0}")
	@ValueSource(strings = { "query string", "formulário", "multipart" })
	@DisplayName("B-1: Dado um usuário logado e o token só como parâmetro _csrf, quando altera dados, então 403; com o cabeçalho, passa")
	void theTokenAsAParameterIsNotAccepted(String where) throws Exception {
		// Arrange
		MockHttpSession session = loggedInSession();
		Instant before = Instant.now();

		// Act
		var withoutHeader = send(where, session, false);
		var withHeader = send(where, session, true);

		// Assert
		assertStandardError(withoutHeader, 403, "Acesso negado",
				"Requisição recusada: token de segurança ausente ou inválido.", pathOf(where), before, Instant.now());
		assertThat(withHeader.andReturn().getResponse().getStatus()).as("with the header the CSRF check passes")
				.isNotEqualTo(403);
	}
}
