package com.santosediego.donorregistry.config;

import static com.santosediego.donorregistry.support.ErrorAssertions.assertStandardError;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.nio.charset.StandardCharsets;
import java.time.Instant;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.santosediego.donorregistry.support.LoginApiTestSupport;

import jakarta.servlet.http.Cookie;

/**
 * The limit of 64 KiB for every body that is not an upload, by the declared Content-Length (MockMvc
 * always declares it). The count of bytes of a body without Content-Length is in BodySizeLimitServerTest.
 * The CSRF token is typed by hand, as in CsrfApiTest.
 */
@ExtendWith(OutputCaptureExtension.class)
class BodySizeLimitApiTest extends LoginApiTestSupport {

	private static final int LIMIT = 64 * 1024;
	private static final String TOKEN = "token-de-teste";
	private static final String MESSAGE = "O corpo da requisição é grande demais. O limite é 64 KB.";

	/** A valid JSON with exactly this many bytes: the object followed by spaces. */
	static byte[] jsonWithSize(String json, int size) {
		byte[] body = (json + " ".repeat(size - json.length())).getBytes(StandardCharsets.UTF_8);
		assertThat(body).hasSize(size);
		return body;
	}

	private MockHttpServletRequestBuilder withToken(MockHttpServletRequestBuilder request) {
		return request.cookie(new Cookie("XSRF-TOKEN", TOKEN)).header("X-XSRF-TOKEN", TOKEN);
	}

	@Test
	@DisplayName("C-1: Dado um corpo de 64 KiB e outro de 64 KiB + 1 byte, quando o administrador envia, então o primeiro é aceito e o segundo recebe 413 no formato padrão, sem o corpo no log")
	void protectedRouteAcceptsTheLimitAndRefusesOneByteMore(CapturedOutput output) throws Exception {
		// Arrange
		MockHttpSession session = loggedInSession();
		byte[] atTheLimit = jsonWithSize("{\"ids\":[1]}", LIMIT);
		byte[] oneMore = jsonWithSize("{\"ids\":[1],\"marker\":\"SEGREDO-NO-CORPO\"}", LIMIT + 1);
		Instant before = Instant.now();

		// Act
		ResultActions accepted = mockMvc.perform(withToken(post("/reports/donors").session(session)
				.contentType(MediaType.APPLICATION_JSON).content(atTheLimit)));
		ResultActions refused = mockMvc.perform(withToken(post("/reports/donors").session(session)
				.contentType(MediaType.APPLICATION_JSON).content(oneMore)));
		Instant after = Instant.now();

		// Assert
		assertThat(accepted.andReturn().getResponse().getStatus()).isEqualTo(200);
		assertStandardError(refused, 413, "Corpo grande demais", MESSAGE, "/reports/donors", before, after);
		// The filter answers before the security headers are written: it sets the two that matter itself
		assertThat(refused.andReturn().getResponse().getHeader("X-Content-Type-Options")).isEqualTo("nosniff");
		assertThat(refused.andReturn().getResponse().getHeader("Cache-Control")).contains("no-store");
		assertThat(output).doesNotContain("SEGREDO-NO-CORPO");
	}

	@Test
	@DisplayName("C-1: Dado um corpo grande demais sem login (com o token), quando envia a uma rota protegida, então 413 e não 401: o filtro vem antes do Spring Security")
	void theFilterRunsBeforeTheLoginCheck() throws Exception {
		// Arrange
		byte[] oneMore = jsonWithSize("{\"ids\":[1]}", LIMIT + 1);
		Instant before = Instant.now();

		// Act
		ResultActions result = mockMvc.perform(withToken(post("/reports/donors")
				.contentType(MediaType.APPLICATION_JSON).content(oneMore)));

		// Assert
		assertStandardError(result, 413, "Corpo grande demais", MESSAGE, "/reports/donors", before, Instant.now());
	}

	@ParameterizedTest(name = "POST {0}")
	@ValueSource(strings = { "/auth/login", "/setup/admin", "/auth/recovery" })
	@DisplayName("C-1: Dado uma rota pública, quando recebe 64 KiB, então a processa; com 1 byte a mais, 413")
	void publicRoutesHaveTheSameLimit(String path) throws Exception {
		// Arrange
		byte[] atTheLimit = jsonWithSize("{}", LIMIT);
		byte[] oneMore = jsonWithSize("{}", LIMIT + 1);
		Instant before = Instant.now();

		// Act
		ResultActions accepted = mockMvc.perform(post(path).contentType(MediaType.APPLICATION_JSON)
				.content(atTheLimit));
		ResultActions refused = mockMvc.perform(post(path).contentType(MediaType.APPLICATION_JSON)
				.content(oneMore));

		// Assert
		assertThat(accepted.andReturn().getResponse().getStatus()).as("the route answers as before").isNotEqualTo(413);
		assertStandardError(refused, 413, "Corpo grande demais", MESSAGE, path, before, Instant.now());
	}
}
