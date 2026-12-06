package com.santosediego.donorregistry.auth.resources;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.santosediego.donorregistry.support.LoginServerTestSupport;

/** C-3 in the test profile (HTTP): MockMvc does not write every attribute of a cookie, a real server does. */
class CsrfCookieServerTest extends LoginServerTestSupport {

	@Test
	@DisplayName("C-3: Dado o cookie do token, quando o servidor o envia, então tem SameSite=Strict e não tem HttpOnly nem Secure; o da sessão continua HttpOnly")
	void cookieAttributes() throws Exception {
		// Arrange
		String route = "/setup/status";

		// Act
		HttpResponse<String> tokenResponse = httpGetPublic(route);
		HttpResponse<String> sessionResponse = httpLogin(password);

		// Assert
		assertThat(tokenResponse.headers().allValues("Set-Cookie")).singleElement().asString()
				.startsWith("XSRF-TOKEN=").contains("Path=/", "SameSite=Strict")
				.doesNotContain("HttpOnly", "Secure");
		assertThat(sessionResponse.headers().allValues("Set-Cookie")).singleElement().asString()
				.startsWith("donor_registry_session=").contains("HttpOnly");
	}
}
