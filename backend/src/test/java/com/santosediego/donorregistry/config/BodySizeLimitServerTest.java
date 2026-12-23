package com.santosediego.donorregistry.config;

import static com.santosediego.donorregistry.support.ErrorAssertions.assertStandardErrorBody;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.InputStreamReader;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.web.server.LocalServerPort;

import com.santosediego.donorregistry.support.LoginServerTestSupport;

/**
 * What only a real server does. MockMvc always knows the size of the body; here the body goes in chunks
 * (Transfer-Encoding: chunked, no Content-Length), and a raw socket declares a size and sends nothing.
 * Sizes of a few MB on purpose: with 100 MB the server stops reading and closes the connection, and the
 * client may get a reset before it reads the 413.
 */
class BodySizeLimitServerTest extends LoginServerTestSupport {

	private static final int LIMIT = 64 * 1024;
	private static final String MESSAGE = "O corpo da requisição é grande demais. O limite é 64 KB.";

	@LocalServerPort
	private int port;

	private final HttpClient client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();

	/** No Content-Length: the client sends it in chunks. */
	private HttpResponse<String> chunked(String path, String contentType, byte[] body) throws Exception {
		HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
				.header("Content-Type", contentType)
				.POST(BodyPublishers.ofInputStream(() -> new ByteArrayInputStream(body))).build();
		return client.send(request, HttpResponse.BodyHandlers.ofString());
	}

	private static byte[] json(int size) {
		return BodySizeLimitApiTest.jsonWithSize("{}", size);
	}

	@Test
	@DisplayName("C-2: Dado um corpo em pedaços, sem Content-Length, quando envia ao login, então 64 KiB é aceito e 1 byte a mais (ou 200 KiB) dá 413 ao contar os bytes")
	void aChunkedBodyIsCountedWhileItIsRead() throws Exception {
		// Arrange
		Instant before = Instant.now();

		// Act
		HttpResponse<String> atTheLimit = chunked("/auth/login", "application/json", json(LIMIT));
		HttpResponse<String> oneMore = chunked("/auth/login", "application/json", json(LIMIT + 1));
		HttpResponse<String> muchMore = chunked("/auth/login", "application/json", json(200 * 1024));

		// Assert
		assertThat(atTheLimit.statusCode()).as("the route answers as before").isEqualTo(401);
		for (HttpResponse<String> refused : java.util.List.of(oneMore, muchMore)) {
			assertThat(refused.statusCode()).isEqualTo(413);
			assertStandardErrorBody(refused.body(), 413, "Corpo grande demais", MESSAGE, "/auth/login", before,
					Instant.now());
		}
	}

	@Test
	@DisplayName("C-2: Dado um formulário em pedaços num DELETE sem login, quando passa do limite, então 413: o filtro vem antes do FormContentFilter, que lê esse corpo")
	void theFilterRunsBeforeTheSpringFormContentFilter() throws Exception {
		// Arrange
		byte[] form = ("a=" + "b".repeat(200 * 1024)).getBytes(StandardCharsets.US_ASCII);
		HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/donors/999999"))
				.header("Content-Type", "application/x-www-form-urlencoded")
				.method("DELETE", BodyPublishers.ofInputStream(() -> new ByteArrayInputStream(form))).build();

		// Act
		HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

		// Assert
		assertThat(response.statusCode()).isEqualTo(413);
	}

	@Test
	@DisplayName("C-2: Dado um Content-Length acima do limite e nenhum byte de corpo enviado, quando chega ao login, então 413 na hora, sem esperar o corpo")
	void aDeclaredSizeAboveTheLimitIsRefusedWithoutReading() throws Exception {
		// Arrange
		String head = "POST /auth/login HTTP/1.1\r\nHost: localhost\r\nContent-Type: application/json\r\n"
				+ "Content-Length: 10000000\r\n\r\n";
		try (Socket socket = new Socket("localhost", port)) {
			socket.setSoTimeout(3000);
			socket.getOutputStream().write(head.getBytes(StandardCharsets.ISO_8859_1));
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
			assertThat(statusLine).startsWith("HTTP/1.1 413");
		}
	}

	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = { "multipart/form-data; boundary=limite", "Multipart/Form-Data; boundary=limite" })
	@DisplayName("C-5: Dado um multipart em pedaços para uma rota que não é de upload, quando envia ao login, então é recusado logo no início com 415, em qualquer caixa")
	void multipartOutsideTheUploadRoutesIsRefusedAtTheStart(String contentType) throws Exception {
		// Arrange
		byte[] body = ("--limite\r\nContent-Disposition: form-data; name=\"x\"\r\n\r\n" + "a".repeat(3 * 1024 * 1024)
				+ "\r\n--limite--\r\n").getBytes(StandardCharsets.US_ASCII);
		Instant before = Instant.now();

		// Act
		HttpResponse<String> response = chunked("/auth/login", contentType, body);

		// Assert
		assertThat(response.statusCode()).isEqualTo(415);
		assertStandardErrorBody(response.body(), 415, "Tipo de conteúdo não aceito",
				"Esta rota não aceita envio de arquivos (multipart).", "/auth/login", before, Instant.now());
	}
}
