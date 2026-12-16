package com.santosediego.donorregistry.report;

import static com.santosediego.donorregistry.support.ErrorAssertions.assertStandardError;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.time.Instant;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;

import com.santosediego.donorregistry.support.LoginApiTestSupport;

import jakarta.servlet.http.Cookie;

/** R-1: the two routes of the report with a real login and the CSRF token typed by hand. */
class ReportAuthApiTest extends LoginApiTestSupport {

	private static final String TOKEN = "token-de-teste";
	private static final String BODY = "{\"ids\":[1]}";

	@Test
	@DisplayName("R-1: Dado ninguém logado, quando chama as duas rotas (o POST com o token), então 401; logado sem o token, o POST dá 403")
	void bothRoutesNeedLoginAndThePostNeedsTheToken() throws Exception {
		// Arrange
		Instant before = Instant.now();
		MockHttpSession session = loggedInSession();

		// Act
		var idsWithoutLogin = mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/donors/ids"));
		var reportWithoutLogin = mockMvc.perform(post("/reports/donors").contentType(MediaType.APPLICATION_JSON)
				.content(BODY).cookie(new Cookie("XSRF-TOKEN", TOKEN)).header("X-XSRF-TOKEN", TOKEN));
		var reportWithoutToken = mockMvc
				.perform(post("/reports/donors").contentType(MediaType.APPLICATION_JSON).content(BODY).session(session));

		// Assert
		assertStandardError(idsWithoutLogin, 401, "Não autorizado", "Autenticação necessária.", "/donors/ids", before,
				Instant.now());
		assertStandardError(reportWithoutLogin, 401, "Não autorizado", "Autenticação necessária.", "/reports/donors",
				before, Instant.now());
		assertStandardError(reportWithoutToken, 403, "Acesso negado",
				"Requisição recusada: token de segurança ausente ou inválido.", "/reports/donors", before,
				Instant.now());
	}
}
