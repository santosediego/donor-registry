package com.santosediego.donorregistry.auth.resources;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.santosediego.donorregistry.support.LoginServerTestSupport;

/**
 * H-2 in the test profile (the only one with the H2 console). The console is a servlet, so only a
 * real server serves it. It is behind the system login; its own login (to the database) stays.
 */
class H2ConsoleServerTest extends LoginServerTestSupport {

	@Test
	@DisplayName("H-2: Dado o perfil test, quando abre o /h2-console sem login do sistema, então recebe 401 no formato do projeto")
	void consoleNeedsTheSystemLogin() throws Exception {
		// Arrange
		String console = "/h2-console/";

		// Act
		HttpResponse<String> response = httpGet(console, null);

		// Assert
		assertThat(response.statusCode()).isEqualTo(401);
		assertThat(response.body()).contains("\"message\":\"Autenticação necessária.\"");
	}

	@Test
	@DisplayName("H-2: Dado o perfil test e o login do sistema, quando abre o /h2-console, então abre, com frames só da mesma origem")
	void consoleOpensAfterTheLoginWithRelaxedFraming() throws Exception {
		// Arrange
		String cookie = cookieOf(httpLogin(password));

		// Act
		HttpResponse<String> response = httpGet("/h2-console/", cookie);

		// Assert
		assertThat(response.statusCode()).isIn(200, 302);
		assertThat(response.headers().firstValue("X-Frame-Options")).hasValue("SAMEORIGIN");
		assertThat(response.headers().firstValue("Content-Security-Policy")).isEmpty();
	}
}
