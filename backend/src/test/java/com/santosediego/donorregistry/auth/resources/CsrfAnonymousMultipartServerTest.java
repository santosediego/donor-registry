package com.santosediego.donorregistry.auth.resources;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.web.server.LocalServerPort;

import com.santosediego.donorregistry.support.LoginServerTestSupport;

/**
 * Proves that a multipart body without login and without the CSRF header is not read. MockMvc cannot:
 * the body is already in memory. Here a raw socket declares 1 MB, sends only the start of it and WAITS.
 * A server that reads the body before answering would wait for the rest, so the answer would never come.
 * The target is a route in the list of upload routes (POST /donors/import), so the size limit of Part 12
 * does not answer first and hide the 403.
 */
class CsrfAnonymousMultipartServerTest extends LoginServerTestSupport {

	@LocalServerPort
	private int port;

	@Test
	@DisplayName("B-1: Dado um multipart sem login e sem o cabeçalho, quando só o começo do corpo foi enviado, então o 403 chega sem esperar o resto")
	void theAnswerComesBeforeTheBodyIsRead() throws Exception {
		// Arrange
		String start = "--limite\r\nContent-Disposition: form-data; name=\"file\"; filename=\"x.csv\"\r\n\r\nNome;";
		String head = "POST /donors/import HTTP/1.1\r\nHost: localhost\r\n"
				+ "Content-Type: multipart/form-data; boundary=limite\r\n" + "Content-Length: 1000000\r\n\r\n";

		try (Socket socket = new Socket("localhost", port)) {
			socket.setSoTimeout(3000);
			socket.getOutputStream().write((head + start).getBytes(StandardCharsets.ISO_8859_1));
			socket.getOutputStream().flush();

			// Act
			String statusLine;
			try {
				statusLine = new BufferedReader(new InputStreamReader(socket.getInputStream(),
						StandardCharsets.ISO_8859_1)).readLine();
			} catch (SocketTimeoutException e) {
				statusLine = "no answer in 3 seconds: the server is waiting for the body";
			}

			// Assert
			assertThat(statusLine).startsWith("HTTP/1.1 403");
		}
	}
}
