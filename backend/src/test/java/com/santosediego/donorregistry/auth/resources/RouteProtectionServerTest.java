package com.santosediego.donorregistry.auth.resources;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.web.server.LocalServerPort;

import com.santosediego.donorregistry.support.LoginServerTestSupport;

/**
 * Only a real server forwards a rejected request to /error. That forward must not become a 401:
 * the firewall's 400 (decided in part 7.3) stays a 400 for someone who is not logged in.
 */
class RouteProtectionServerTest extends LoginServerTestSupport {

	@LocalServerPort
	private int port;

	@Test
	@DisplayName("Dado uma URL recusada pelo firewall, quando chega sem login a um servidor real, então continua 400 (o redirecionamento interno para /error não vira 401)")
	void firewallRejectionIsNotTurnedInto401() throws Exception {
		// Arrange
		String target = "//donors";

		// Act
		String response = sendRaw(target);

		// Assert
		assertThat(response).matches("(?s)HTTP/1\\.[01] 400 .*");
	}

	private String sendRaw(String target) throws IOException {
		try (Socket socket = new Socket("localhost", port)) {
			socket.getOutputStream().write(("GET " + target + " HTTP/1.0\r\n\r\n").getBytes(StandardCharsets.ISO_8859_1));
			socket.getOutputStream().flush();
			return new String(socket.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
		}
	}
}
