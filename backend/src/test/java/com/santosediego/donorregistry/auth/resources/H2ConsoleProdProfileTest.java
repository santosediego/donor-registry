package com.santosediego.donorregistry.auth.resources;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import com.santosediego.donorregistry.support.LoginServerTestSupport;

/** H-2: the real prod properties (only the database is replaced): the H2 console does not exist, even for who is logged in. */
@ActiveProfiles(profiles = "prod", inheritProfiles = false)
@TestPropertySource(properties = { "spring.datasource.url=jdbc:h2:mem:console_prod;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
		"spring.datasource.username=sa", "spring.datasource.password=", "spring.liquibase.contexts=prod" })
class H2ConsoleProdProfileTest extends LoginServerTestSupport {

	@Test
	@DisplayName("H-2: Dado o perfil prod, quando um usuário logado abre o /h2-console, então não existe (404)")
	void consoleDoesNotExist() throws Exception {
		// Arrange
		String cookie = cookieOf(httpLogin(password));

		// Act
		int status = httpGet("/h2-console/", cookie).statusCode();

		// Assert
		assertThat(status).isEqualTo(404);
	}
}
