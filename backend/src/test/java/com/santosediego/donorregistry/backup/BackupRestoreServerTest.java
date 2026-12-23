package com.santosediego.donorregistry.backup;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.Socket;
import java.net.URI;
import java.net.SocketTimeoutException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import com.santosediego.donorregistry.auth.repositories.UserAccountRepository;
import com.santosediego.donorregistry.auth.services.PasswordHasher;
import com.santosediego.donorregistry.auth.services.SetupCodeFile;
import com.santosediego.donorregistry.auth.services.SetupCodeVerifier;
import com.santosediego.donorregistry.donor.repositories.DonorRepository;

import tools.jackson.databind.json.JsonMapper;

/**
 * What only a real server does: the size limit of the public restoration (with and without
 * Content-Length), the order "code before the body" over a raw socket, and the multipart refusal. The limit
 * is 1 MB here so a few MB are enough: with the real 32 MB the server would close the connection and the
 * client could get a reset before it reads the 413.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
		"spring.datasource.url=jdbc:h2:mem:donor_registry_backup_server_test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
		"spring.liquibase.contexts=prod", "app.backup.max-file-size=1MB",
		// Below the 3 MB multipart of the test below: if the filter let it through, Tomcat would fail on the size
		"spring.servlet.multipart.max-file-size=1MB", "spring.servlet.multipart.max-request-size=1MB" })
class BackupRestoreServerTest extends BackupApiTestSupport {

	private static final String PATH = "/setup/restore";
	private static final int ONE_MB = 1024 * 1024;

	@LocalServerPort
	private int port;

	private final HttpClient client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();

	@Autowired
	BackupRestoreServerTest(MockMvc mockMvc, SetupCodeVerifier verifier, UserAccountRepository accounts,
			SetupCodeFile codeFile, JsonMapper jsonMapper, JdbcTemplate jdbc, DonorRepository donors) {
		super(mockMvc, verifier, accounts, codeFile, jsonMapper, jdbc, donors);
	}

	private String head(String codeHeader, String lengthHeader) {
		return "POST " + PATH + " HTTP/1.1\r\nHost: localhost\r\nContent-Type: application/octet-stream\r\n"
				+ (codeHeader == null ? "" : "X-Setup-Code: " + codeHeader + "\r\n") + lengthHeader + "\r\n\r\n";
	}

	private static void chunk(OutputStream out, byte[] bytes) throws IOException {
		out.write((Integer.toHexString(bytes.length) + "\r\n").getBytes(StandardCharsets.US_ASCII));
		out.write(bytes);
		out.write("\r\n".getBytes(StandardCharsets.US_ASCII));
		out.flush();
	}

	private static String statusLine(Socket socket) throws IOException {
		try {
			return new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.ISO_8859_1))
					.readLine();
		} catch (SocketTimeoutException e) {
			return "no answer in 3 seconds: the server is waiting for the body";
		}
	}

	/** A small body that starts like a real one: 2 bytes of size, a password, and then the filler. */
	private static byte[] framePrefix() {
		return BackupFiles.frame("abcde", new byte[0]);
	}

	@Test
	@DisplayName("B-9: Dado um Content-Length acima do limite e nenhum byte enviado, sem o código, quando chega, então 413 na hora")
	void aDeclaredSizeAboveTheLimitIsRefusedWithoutReading() throws Exception {
		// Arrange
		try (Socket socket = new Socket("localhost", port)) {
			socket.setSoTimeout(3000);
			socket.getOutputStream().write(head(null, "Content-Length: " + (50 * ONE_MB)).getBytes(StandardCharsets.ISO_8859_1));
			socket.getOutputStream().flush();

			// Act and Assert
			assertThat(statusLine(socket)).startsWith("HTTP/1.1 413");
		}
	}

	@Test
	@DisplayName("B-9: Dado um corpo em pedaços sem o código, quando só o começo foi enviado, então a resposta 403 chega sem esperar o resto (o corpo não é lido)")
	void withoutTheCodeTheBodyIsNotRead() throws Exception {
		// Arrange
		try (Socket socket = new Socket("localhost", port)) {
			socket.setSoTimeout(3000);
			socket.getOutputStream().write(head(null, "Transfer-Encoding: chunked").getBytes(StandardCharsets.ISO_8859_1));
			chunk(socket.getOutputStream(), framePrefix());
			// The end of the body (the last chunk) is never sent

			// Act and Assert
			assertThat(statusLine(socket)).startsWith("HTTP/1.1 403");
		}
	}

	@Test
	@DisplayName("B-9: Dado o código certo e um corpo em pedaços sem Content-Length, quando passa do limite, então 413 ao contar os bytes")
	void withTheCodeAChunkedBodyIsCountedAndCutAtTheLimit() throws Exception {
		// Arrange
		try (Socket socket = new Socket("localhost", port)) {
			socket.setSoTimeout(5000);
			OutputStream out = socket.getOutputStream();
			out.write(head(code, "Transfer-Encoding: chunked").getBytes(StandardCharsets.ISO_8859_1));
			chunk(out, framePrefix());

			// Act
			try {
				byte[] filler = new byte[64 * 1024];
				Arrays.fill(filler, (byte) 'x');
				for (int sent = 0; sent < 3 * ONE_MB; sent += filler.length) {
					chunk(out, filler);
				}
			} catch (IOException e) {
				// The server stopped reading and answered: what matters is what it said
			}

			// Assert
			assertThat(statusLine(socket)).startsWith("HTTP/1.1 413");
		}
		assertThat(accounts.count()).isZero();
	}

	@Test
	@DisplayName("B-9: Dado o código certo e um arquivo acima de 64 KiB mas dentro do limite da rota, quando restaura pelo servidor real, então 200 e o sistema passa a ter administrador")
	void withTheCodeAFileWithinTheLimitIsRestored() throws Exception {
		// Arrange
		byte[] file = BackupFiles.seal(BackupFiles.minimalContent("diego", new PasswordHasher().hash("frase de teste do servidor"),
				150_000), PASSWORD);
		assertThat(file.length).as("above the global limit of 64 KiB, below the 1 MB of this test").isBetween(65_537, ONE_MB);
		HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + PATH))
				.header("Content-Type", "application/octet-stream").header("X-Setup-Code", code)
				.POST(BodyPublishers.ofByteArray(BackupFiles.frame(PASSWORD, file))).build();

		// Act
		HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

		// Assert
		assertThat(response.statusCode()).isEqualTo(200);
		assertThat(accounts.count()).isEqualTo(1);
		assertThat(client.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/setup/status")).build(),
				HttpResponse.BodyHandlers.ofString()).body()).contains("\"setupRequired\":false");
	}

	@Test
	@DisplayName("B-9: Dado um multipart para a restauração, quando envia com o código errado, então 415 sem ler o corpo nem verificar o código (a tentativa não é contada)")
	void multipartIsRefusedBeforeTheCodeIsChecked() throws Exception {
		// Arrange
		// A multipart that declares 3 MB and sends nothing: the filter refuses it at the start. If it let it
		// through, Tomcat would wait for the parts (and the 1 MB multipart limit of this test would apply)
		String multipartHead = "POST " + PATH + " HTTP/1.1\r\nHost: localhost\r\n"
				+ "Content-Type: multipart/form-data; boundary=limite-de-teste\r\nX-Setup-Code: " + wrongCode() + "\r\n"
				+ "Content-Length: " + (3 * ONE_MB) + "\r\n\r\n";
		String refusedLine;
		try (Socket socket = new Socket("localhost", port)) {
			socket.setSoTimeout(3000);
			socket.getOutputStream().write(multipartHead.getBytes(StandardCharsets.ISO_8859_1));
			socket.getOutputStream().flush();
			refusedLine = statusLine(socket);
		}
		HttpRequest wrongCodeAgain = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + PATH))
				.header("Content-Type", "application/octet-stream").header("X-Setup-Code", wrongCode())
				.POST(BodyPublishers.ofByteArray(framePrefix())).build();

		// Act
		HttpResponse<String> next = client.send(wrongCodeAgain, HttpResponse.BodyHandlers.ofString());

		// Assert
		assertThat(refusedLine).startsWith("HTTP/1.1 415");
		assertThat(next.statusCode()).isEqualTo(403);
		assertThat(next.body()).as("the multipart request did not use an attempt").contains("\"attemptsLeft\":4");
	}
}
