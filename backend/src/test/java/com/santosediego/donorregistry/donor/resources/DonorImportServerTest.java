package com.santosediego.donorregistry.donor.resources;

import static com.santosediego.donorregistry.support.ErrorAssertions.assertStandardErrorBody;
import static com.santosediego.donorregistry.support.ImportFiles.file;
import static com.santosediego.donorregistry.support.ImportFiles.utf8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import com.santosediego.donorregistry.donor.services.DonorCsvReader;
import com.santosediego.donorregistry.support.LoginServerTestSupport;

/**
 * What only a real server does: the multipart limit and where the upload is kept. The folder Tomcat
 * would use for temporary files is a folder of this test, listed while the request is running
 * (afterwards Tomcat has already deleted its files, so looking then would prove nothing).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
		"spring.servlet.multipart.location=${user.dir}/target/multipart-test" })
class DonorImportServerTest extends LoginServerTestSupport {

	private static final String PATH = "/donors/import";
	private static final String TOKEN = "token-de-teste";
	private static final String BOUNDARY = "limite-de-teste";
	private static final Path UPLOADS = Path.of("target", "multipart-test").toAbsolutePath();

	@LocalServerPort
	private int port;
	@MockitoSpyBean
	private DonorCsvReader reader;

	private HttpResponse<String> upload(String session, byte[] file) throws Exception {
		ByteArrayOutputStream body = new ByteArrayOutputStream();
		body.writeBytes(("--" + BOUNDARY + "\r\n"
				+ "Content-Disposition: form-data; name=\"file\"; filename=\"../x.csv\"\r\n"
				+ "Content-Type: text/csv\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
		body.writeBytes(file);
		body.writeBytes(("\r\n--" + BOUNDARY + "--\r\n").getBytes(StandardCharsets.US_ASCII));
		HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + PATH))
				.header("Content-Type", "multipart/form-data; boundary=" + BOUNDARY)
				.header("Cookie", session + "; XSRF-TOKEN=" + TOKEN).header("X-XSRF-TOKEN", TOKEN)
				.POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray())).build();
		return HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
	}

	@Test
	@DisplayName("I-11/I-12: Dado o servidor real, quando envia 5 MB, então aceita sem gravar em disco; com 1 byte a mais dá 413")
	void keepsTheUploadInMemoryAndCutsAboveFiveMegabytes() throws Exception {
		// Arrange
		Files.createDirectories(UPLOADS);
		List<String> filesDuringTheRequest = new ArrayList<>();
		List<String> calls = new ArrayList<>();
		doAnswer(invocation -> {
			calls.add("read");
			filesDuringTheRequest.addAll(Arrays.asList(new File(UPLOADS.toString()).list()));
			return invocation.callRealMethod();
		}).when(reader).read(any());
		String session = cookieOf(httpLogin(password));
		byte[] header = utf8(file());
		byte[] atTheLimit = Arrays.copyOf(header, 5 * 1_048_576);
		Arrays.fill(atTheLimit, header.length, atTheLimit.length, (byte) '\n');
		Instant before = Instant.now();

		// Act
		HttpResponse<String> accepted = upload(session, atTheLimit);
		HttpResponse<String> tooLarge = upload(session, Arrays.copyOf(atTheLimit, atTheLimit.length + 1));

		// Assert
		assertThat(accepted.statusCode()).isEqualTo(200);
		assertThat(accepted.body()).isEqualTo("{\"inserted\":0,\"skipped\":0}");
		assertThat(calls).as("only the accepted file reaches the reader").hasSize(1);
		assertThat(filesDuringTheRequest).isEmpty();
		assertThat(tooLarge.statusCode()).isEqualTo(413);
		assertStandardErrorBody(tooLarge.body(), 413, "Arquivo grande demais",
				"O arquivo enviado é grande demais. O limite é 5 MB.", PATH, before, Instant.now());
	}
}
