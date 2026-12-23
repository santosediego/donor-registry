package com.santosediego.donorregistry.auth.resources;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

import com.santosediego.donorregistry.support.LoginServerTestSupport;

/** The test client plays the part of the proxy: it is the only trusted address. */
@TestPropertySource(properties = "app.trusted-proxies=127.0.0.1")
class TrustedProxyServerTest extends LoginServerTestSupport {

	@Test
	@DisplayName("Dado o proxy confiável, quando cada erro vem de um cliente diferente, então cada um tem o seu limite")
	void trustedProxyTellsTheClientAddress() throws Exception {
		// Arrange
		List<Integer> statuses = new ArrayList<>();

		// Act
		for (int i = 1; i <= 6; i++) {
			statuses.add(httpLogin(password + "x", "X-Forwarded-For", "203.0.113." + i).statusCode());
		}

		// Assert
		assertThat(statuses).containsOnly(401);
	}

	@Test
	@DisplayName("Dado um cliente que forja o começo do X-Forwarded-For, quando o proxy acrescenta o endereço real, então o limite usa o real")
	void forgedPartOfTheHeaderIsIgnored() throws Exception {
		// Arrange
		List<Integer> statuses = new ArrayList<>();

		// Act
		for (int i = 1; i <= 5; i++) {
			statuses.add(httpLogin(password + "x", "X-Forwarded-For", "198.51.100." + i + ", 192.0.2.50")
					.statusCode());
		}

		// Assert
		assertThat(statuses).containsExactly(401, 401, 401, 401, 429);
	}
}
