package com.santosediego.donorregistry.settings.resources;

import static com.santosediego.donorregistry.support.ErrorAssertions.assertStandardErrorBody;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;

import com.santosediego.donorregistry.settings.LogoImages;
import com.santosediego.donorregistry.support.LoginServerTestSupport;

/** Smoke test of what only a real server does: the multipart limit and the reading of the body. */
class LogoUploadServerTest extends LoginServerTestSupport {

	private static final String PATH = "/settings/logo";
	private static final String TOKEN = "token-de-teste";
	private static final String BOUNDARY = "limite-de-teste";

	@LocalServerPort
	private int port;
	@Autowired
	private JdbcTemplate jdbc;

	private static byte[] multipartBody(byte[] file) {
		ByteArrayOutputStream body = new ByteArrayOutputStream();
		body.writeBytes(("--" + BOUNDARY + "\r\n"
				+ "Content-Disposition: form-data; name=\"file\"; filename=\"logo.png\"\r\n"
				+ "Content-Type: image/png\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
		body.writeBytes(file);
		body.writeBytes(("\r\n--" + BOUNDARY + "--\r\n").getBytes(StandardCharsets.US_ASCII));
		return body.toByteArray();
	}

	private HttpResponse<String> upload(String session, boolean withToken, String contentType, byte[] body)
			throws Exception {
		HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + PATH))
				.header("Content-Type", contentType).PUT(HttpRequest.BodyPublishers.ofByteArray(body));
		if (withToken) {
			request.header("Cookie", session + "; XSRF-TOKEN=" + TOKEN).header("X-XSRF-TOKEN", TOKEN);
		} else {
			request.header("Cookie", session);
		}
		return HttpClient.newHttpClient().send(request.build(), HttpResponse.BodyHandlers.ofString());
	}

	@Test
	@DisplayName("L-5: Dado o servidor real, quando o arquivo passa do limite ou o multipart está quebrado, então 413 ou 400 e nada é gravado")
	void theServerRefusesAHugeOrBrokenUpload() throws Exception {
		// Arrange
		jdbc.update("UPDATE tb_entity_logo SET content = NULL, content_type = NULL, updated_at = NULL");
		String session = cookieOf(httpLogin(password));
		String multipart = "multipart/form-data; boundary=" + BOUNDARY;
		byte[] tooLarge = multipartBody(LogoImages.pngWithSize(1_048_577));
		// Without the token the body is never read, so its size does not matter here. 1.5 MB is under the 2 MB
		// Tomcat discards before closing the connection: a bigger one could make the client see the reset
		// instead of the 403, and the test would fail now and then
		byte[] withoutToken = multipartBody(new byte[1_500_000]);
		Instant before = Instant.now();

		// Act
		HttpResponse<String> large = upload(session, true, multipart, tooLarge);
		// Part 12: the token only comes from the header, so without it the body is not read
		HttpResponse<String> largeWithoutToken = upload(session, false, multipart, withoutToken);
		HttpResponse<String> broken = upload(session, true, "multipart/form-data",
				"lixo".getBytes(StandardCharsets.US_ASCII));

		// Assert
		assertThat(large.statusCode()).isEqualTo(413);
		assertStandardErrorBody(large.body(), 413, "Arquivo grande demais",
				"O arquivo enviado é grande demais. O limite é 1 MB.", PATH, before, Instant.now());
		// Refused by the CSRF check before the body is read: the standard 403, not the size limit
		assertThat(largeWithoutToken.statusCode()).isEqualTo(403);
		assertStandardErrorBody(largeWithoutToken.body(), 403, "Acesso negado",
				"Requisição recusada: token de segurança ausente ou inválido.", PATH, before, Instant.now());
		assertThat(broken.statusCode()).isEqualTo(400);
		assertStandardErrorBody(broken.body(), 400, "Requisição inválida", "Envio de arquivo inválido.", PATH, before,
				Instant.now());
		assertThat(jdbc.queryForObject("SELECT content FROM tb_entity_logo", byte[].class)).isNull();
	}
}
