package com.santosediego.donorregistry.auth.resources;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import com.santosediego.donorregistry.support.LoginServerTestSupport;

/** The real dev properties, with only the database replaced by an H2 of its own. */
@ActiveProfiles(profiles = "dev", inheritProfiles = false)
@TestPropertySource(properties = { "spring.datasource.url=jdbc:h2:mem:cookie_dev;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
		"spring.datasource.username=sa", "spring.datasource.password=", "spring.liquibase.contexts=prod" })
class SessionCookieDevProfileTest extends LoginServerTestSupport {

	@Test
	@DisplayName("Dado o perfil dev, quando faz login, então o cookie tem HttpOnly, SameSite=Strict e não tem Secure")
	void cookieAttributes() throws Exception {
		// Arrange
		String expectedName = "donor_registry_session=";

		// Act
		HttpResponse<String> response = httpLogin(password);

		// Assert
		assertThat(response.headers().firstValue("Set-Cookie")).get().asString().startsWith(expectedName)
				.contains("Path=/", "HttpOnly", "SameSite=Strict")
				.doesNotContain("Secure");
	}
}
