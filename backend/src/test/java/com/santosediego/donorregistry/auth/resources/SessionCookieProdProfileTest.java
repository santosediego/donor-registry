package com.santosediego.donorregistry.auth.resources;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import com.santosediego.donorregistry.support.LoginServerTestSupport;

/** The real prod properties, with only the database replaced by an H2 of its own. */
@ActiveProfiles(profiles = "prod", inheritProfiles = false)
@TestPropertySource(properties = { "spring.datasource.url=jdbc:h2:mem:cookie_prod;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
		"spring.datasource.username=sa", "spring.datasource.password=", "spring.liquibase.contexts=prod" })
class SessionCookieProdProfileTest extends LoginServerTestSupport {

	@Test
	@DisplayName("Dado o perfil prod, quando faz login, então o cookie tem HttpOnly, SameSite=Strict e tem Secure")
	void cookieAttributes() throws Exception {
		// Arrange
		String expectedName = "donor_registry_session=";

		// Act
		HttpResponse<String> response = httpLogin(password);

		// Assert
		assertThat(response.headers().firstValue("Set-Cookie")).get().asString().startsWith(expectedName)
				.contains("Path=/", "HttpOnly", "SameSite=Strict")
				.contains("Secure");
	}

	@Test
	@DisplayName("Dado o perfil prod, quando o servidor entrega o cookie do token CSRF, então tem SameSite=Strict, Secure e não tem HttpOnly")
	void csrfCookieAttributes() throws Exception {
		// Arrange
		String route = "/setup/status";

		// Act
		HttpResponse<String> response = httpGetPublic(route);

		// Assert
		assertThat(response.headers().firstValue("Set-Cookie")).get().asString().startsWith("XSRF-TOKEN=")
				.contains("Path=/", "SameSite=Strict", "Secure")
				.doesNotContain("HttpOnly");
	}
}
