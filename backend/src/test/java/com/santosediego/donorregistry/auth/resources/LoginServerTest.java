package com.santosediego.donorregistry.auth.resources;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.santosediego.donorregistry.support.LoginServerTestSupport;

class LoginServerTest extends LoginServerTestSupport {

	@Test
	@DisplayName("Dado um login no perfil test, quando olha o cookie, então tem nome, Path, HttpOnly, SameSite=Strict e não tem Secure")
	void cookieAttributes() throws Exception {
		// Arrange
		String expectedName = "donor_registry_session=";

		// Act
		HttpResponse<String> response = httpLogin(password);

		// Assert
		assertThat(response.headers().allValues("Set-Cookie")).singleElement().asString().startsWith(expectedName)
				.contains("Path=/", "HttpOnly", "SameSite=Strict")
				.doesNotContain("Secure", "Max-Age", "Domain");
	}

	@Test
	@DisplayName("Dado o cookie de um login, quando faz logout, então o mesmo cookie não é mais aceito")
	void cookieIsUselessAfterLogout() throws Exception {
		// Arrange
		String cookie = cookieOf(httpLogin(password));
		int before = protectedRouteStatus(cookie);

		// Act
		httpLogout(cookie);

		// Assert
		assertThat(before).isEqualTo(200);
		assertThat(protectedRouteStatus(cookie)).isEqualTo(401);
	}

	@Test
	@DisplayName("Dado uma sessão anterior, quando faz login enviando o cookie dela, então vem outro identificador e o antigo não vale")
	void loginChangesTheSessionId() throws Exception {
		// Arrange
		String old = cookieOf(httpLogin(password));

		// Act
		String renewed = cookieOf(httpLogin(password, "Cookie", old));

		// Assert
		assertThat(renewed).isNotEqualTo(old);
		assertThat(protectedRouteStatus(old)).isEqualTo(401);
		assertThat(protectedRouteStatus(renewed)).isEqualTo(200);
	}

	@Test
	@DisplayName("Dado nenhum proxy confiável, quando cada erro traz um X-Forwarded-For diferente, então o cabeçalho é ignorado e bloqueia")
	void forwardedHeaderFromAStrangerIsIgnored() throws Exception {
		// Arrange
		List<Integer> statuses = new ArrayList<>();

		// Act
		for (int i = 1; i <= 5; i++) {
			statuses.add(httpLogin(password + "x", "X-Forwarded-For", "203.0.113." + i).statusCode());
		}

		// Assert
		assertThat(statuses).containsExactly(401, 401, 401, 401, 429);
	}
}
