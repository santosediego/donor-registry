package com.santosediego.donorregistry.auth.resources;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

import com.santosediego.donorregistry.support.LoginServerTestSupport;

/** There is a proxy configured, but the requests do not come from it (they come from 127.0.0.1). */
@TestPropertySource(properties = "app.trusted-proxies=192.0.2.10")
class UntrustedProxyServerTest extends LoginServerTestSupport {

	@Test
	@DisplayName("Dado um pedido que não vem do proxy confiável, quando traz X-Forwarded-For, então é ignorado")
	void headerFromOutsideTheProxyIsIgnored() throws Exception {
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
