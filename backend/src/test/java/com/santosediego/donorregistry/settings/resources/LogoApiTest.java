package com.santosediego.donorregistry.settings.resources;

import static com.santosediego.donorregistry.support.ErrorAssertions.assertFieldErrors;
import static com.santosediego.donorregistry.support.ErrorAssertions.assertStandardError;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.Map;
import java.util.stream.Stream;

import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import com.santosediego.donorregistry.settings.LogoImages;
import com.santosediego.donorregistry.settings.dto.LogoDTO;
import com.santosediego.donorregistry.settings.entities.EntityLogo;
import com.santosediego.donorregistry.support.LoginApiTestSupport;

import jakarta.persistence.EntityManagerFactory;
import jakarta.servlet.http.Cookie;

/**
 * GET, PUT and DELETE /settings/logo, with a real login and the CSRF token typed by hand. The H2 is
 * shared, so the logo and the settings are emptied before and after each test. The images are made
 * by LogoImages. MockMvc does not apply the multipart limit of the server (see
 * LogoUploadServerTest): the size refused here is refused by the application itself.
 */
class LogoApiTest extends LoginApiTestSupport {

	private static final String PATH = "/settings/logo";
	private static final String TOKEN = "token-de-teste";
	private static final int ONE_MIB = 1_048_576;

	private static final String EMPTY = "O arquivo está vazio.";
	private static final String MISSING = "Envie o arquivo no campo \"file\".";
	private static final String WRONG_FORMAT = "O logo deve ser uma imagem PNG ou JPG.";
	private static final String TOO_MANY_PIXELS = "O logo deve ter no máximo 2000 pixels de largura e de altura.";
	private static final String UNREADABLE = "Não foi possível ler a imagem. Salve-a de novo como PNG ou JPEG comum (RGB).";
	private static final String TOO_LARGE = "O arquivo enviado é grande demais. O limite é 1 MB.";

	@Autowired
	private JdbcTemplate jdbc;
	@Autowired
	private EntityManagerFactory entityManagerFactory;

	@BeforeEach
	@AfterEach
	void removeTheLogoAndTheSettings() {
		jdbc.update("UPDATE tb_entity_logo SET content = NULL, content_type = NULL, updated_at = NULL");
		jdbc.update("UPDATE tb_entity_settings SET name = NULL, phone = NULL, email = NULL, updated_at = NULL");
	}

	private byte[] savedContent() {
		return jdbc.queryForObject("SELECT content FROM tb_entity_logo", byte[].class);
	}

	private static MockMultipartFile file(byte[] content) {
		return new MockMultipartFile("file", "logo.png", "image/png", content);
	}

	private ResultActions upload(MockHttpSession session, MockMultipartFile file) throws Exception {
		return mockMvc.perform(multipart(HttpMethod.PUT, PATH).file(file).session(session)
				.cookie(new Cookie("XSRF-TOKEN", TOKEN)).header("X-XSRF-TOKEN", TOKEN));
	}

	private ResultActions upload(MockHttpSession session, byte[] content) throws Exception {
		return upload(session, file(content));
	}

	private ResultActions remove(MockHttpSession session) throws Exception {
		return mockMvc.perform(delete(PATH).session(session).cookie(new Cookie("XSRF-TOKEN", TOKEN))
				.header("X-XSRF-TOKEN", TOKEN));
	}

	private static void assertDownload(ResultActions result, String contentType, byte[] content) throws Exception {
		result.andExpect(status().isOk()).andExpect(header().string("Content-Type", contentType));
		assertThat(result.andReturn().getResponse().getContentAsByteArray()).isEqualTo(content);
	}

	private static void assertFileRefused(ResultActions result, String message, Instant before) throws Exception {
		assertStandardError(result, 400, "Dados inválidos", "Há campos com valores inválidos.", PATH, before,
				Instant.now());
		assertFieldErrors(result, Map.of("file", message));
	}

	@Test
	@DisplayName("L-1: Dado ninguém logado, quando chama GET, PUT e DELETE (com o token CSRF), então os três recebem 401 e o logo não muda")
	void withoutLoginTheThreeRoutesAnswer401() throws Exception {
		// Arrange
		byte[] logo = LogoImages.png(8, 8);
		upload(loggedInSession(), logo).andExpect(status().isOk());
		Cookie cookie = new Cookie("XSRF-TOKEN", TOKEN);
		Instant before = Instant.now();

		// Act
		var read = mockMvc.perform(MockMvcRequestBuilders.get(PATH));
		var write = mockMvc.perform(multipart(HttpMethod.PUT, PATH).file(file(LogoImages.png(4, 4))).cookie(cookie)
				.header("X-XSRF-TOKEN", TOKEN));
		var erase = mockMvc.perform(delete(PATH).cookie(cookie).header("X-XSRF-TOKEN", TOKEN));

		// Assert
		for (ResultActions result : new ResultActions[] { read, write, erase }) {
			assertStandardError(result, 401, "Não autorizado", "Autenticação necessária.", PATH, before, Instant.now());
		}
		assertThat(savedContent()).isEqualTo(logo);
	}

	@Test
	@DisplayName("L-1: Dado um usuário logado, quando faz PUT ou DELETE sem o token CSRF, então 403 e o logo não muda")
	void changingWithoutTheCsrfTokenIsRefused() throws Exception {
		// Arrange
		MockHttpSession session = loggedInSession();
		byte[] logo = LogoImages.png(8, 8);
		upload(session, logo).andExpect(status().isOk());
		Instant before = Instant.now();

		// Act
		var write = mockMvc.perform(multipart(HttpMethod.PUT, PATH).file(file(LogoImages.png(4, 4))).session(session));
		var erase = mockMvc.perform(delete(PATH).session(session));

		// Assert
		String message = "Requisição recusada: token de segurança ausente ou inválido.";
		assertStandardError(write, 403, "Acesso negado", message, PATH, before, Instant.now());
		assertStandardError(erase, 403, "Acesso negado", message, PATH, before, Instant.now());
		assertThat(savedContent()).isEqualTo(logo);
	}

	@Test
	@DisplayName("L-2: Dado que não há logo, quando lê, então o logo dá 404 no formato padrão e as configurações trazem hasLogo falso")
	void withoutALogoReadingItAnswers404() throws Exception {
		// Arrange
		MockHttpSession session = loggedInSession();
		Instant before = Instant.now();

		// Act
		ResultActions logo = get(PATH, session);
		ResultActions settings = get("/settings", session);

		// Assert
		assertStandardError(logo, 404, "Recurso não encontrado", "Nenhum logo cadastrado.", PATH, before, Instant.now());
		settings.andExpect(status().isOk()).andExpect(jsonPath("$.hasLogo").value(false));
	}

	static Stream<Arguments> acceptedFormats() {
		return Stream.of(
				Arguments.of(Named.of("PNG", LogoImages.png(64, 32)), "image/png"),
				Arguments.of(Named.of("JPEG", LogoImages.jpeg(64, 32)), "image/jpeg"));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("acceptedFormats")
	@DisplayName("L-3: Dado uma imagem válida, quando envia e baixa, então voltam os mesmos bytes, com o tipo certo e nosniff")
	void theSameBytesComeBack(byte[] logo, String contentType) throws Exception {
		// Arrange
		MockHttpSession session = loggedInSession();

		// Act
		ResultActions sent = upload(session, logo);
		ResultActions received = get(PATH, session);

		// Assert
		sent.andExpect(status().isOk()).andExpect(jsonPath("$.hasLogo").value(true));
		assertDownload(received, contentType, logo);
		received.andExpect(header().string("X-Content-Type-Options", "nosniff"))
				.andExpect(header().string("Content-Security-Policy", "default-src 'none'; frame-ancestors 'none'"));
	}

	@Test
	@DisplayName("L-4: Dado um PNG enviado como image/jpeg e com nome .jpg, quando baixa, então é servido como PNG")
	void theTypeComesFromTheContent() throws Exception {
		// Arrange
		MockHttpSession session = loggedInSession();
		byte[] logo = LogoImages.png(8, 8);

		// Act
		ResultActions sent = upload(session, new MockMultipartFile("file", "foto.jpg", "image/jpeg", logo));
		ResultActions received = get(PATH, session);

		// Assert
		sent.andExpect(status().isOk());
		assertDownload(received, "image/png", logo);
	}

	static Stream<Named<byte[]>> otherFormats() {
		return Stream.of(
				Named.of("texto", "isto não é uma imagem".getBytes(StandardCharsets.UTF_8)),
				Named.of("HTML", "<html><script>alert(1)</script></html>".getBytes(StandardCharsets.UTF_8)),
				Named.of("SVG", "<svg xmlns=\"http://www.w3.org/2000/svg\" onload=\"alert(1)\"/>"
						.getBytes(StandardCharsets.UTF_8)),
				// A real GIF, which ImageIO can read: it is refused by the rule, not by being broken
				Named.of("GIF", LogoImages.gif(8, 8)),
				// The start of a WebP file: "RIFF", four bytes of size, "WEBP"
				Named.of("WebP", "RIFF\0\0\0\0WEBPVP8 ".getBytes(StandardCharsets.US_ASCII)));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("otherFormats")
	@DisplayName("L-4: Dado um arquivo que não é PNG nem JPEG, mesmo com nome .png e tipo image/png, quando envia, então 400 e nada é gravado")
	void otherFormatsAreRefused(byte[] content) throws Exception {
		// Arrange
		MockHttpSession session = loggedInSession();
		Instant before = Instant.now();

		// Act
		ResultActions result = upload(session, content);

		// Assert
		assertFileRefused(result, WRONG_FORMAT, before);
		assertThat(savedContent()).isNull();
	}

	@Test
	@DisplayName("L-5: Dado um arquivo de exatamente 1 MiB e outro com 1 byte a mais, quando envia, então o primeiro entra e o segundo dá 413")
	void theSizeLimitIsExact() throws Exception {
		// Arrange
		MockHttpSession session = loggedInSession();
		byte[] atTheLimit = LogoImages.pngWithSize(ONE_MIB);
		byte[] oneByteMore = LogoImages.pngWithSize(ONE_MIB + 1);
		Instant before = Instant.now();

		// Act
		ResultActions accepted = upload(session, atTheLimit);
		ResultActions refused = upload(session, oneByteMore);

		// Assert
		accepted.andExpect(status().isOk());
		assertStandardError(refused, 413, "Arquivo grande demais", TOO_LARGE, PATH, before, Instant.now());
		assertThat(savedContent()).isEqualTo(atTheLimit);
	}

	@Test
	@DisplayName("L-5: Dado um arquivo vazio ou sem a parte file, quando envia, então 400 e nada é gravado")
	void anEmptyOrMissingFileIsRefused() throws Exception {
		// Arrange
		MockHttpSession session = loggedInSession();
		Instant before = Instant.now();

		// Act
		ResultActions empty = upload(session, new byte[0]);
		ResultActions otherName = upload(session,
				new MockMultipartFile("logo", "logo.png", "image/png", LogoImages.png(8, 8)));

		// Assert
		assertFileRefused(empty, EMPTY, before);
		assertFileRefused(otherName, MISSING, before);
		assertThat(savedContent()).isNull();
	}

	static Stream<Named<byte[]>> sidesAtTheLimit() {
		return Stream.of(
				Named.of("2000 x 2000", LogoImages.png(2000, 2000)),
				Named.of("2000 x 1", LogoImages.png(2000, 1)),
				Named.of("1 x 2000", LogoImages.jpeg(1, 2000)));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("sidesAtTheLimit")
	@DisplayName("L-6: Dado uma imagem no limite de dimensões, quando envia, então é aceita")
	void sidesAtTheLimitAreAccepted(byte[] logo) throws Exception {
		// Arrange
		MockHttpSession session = loggedInSession();

		// Act
		ResultActions result = upload(session, logo);

		// Assert
		result.andExpect(status().isOk());
		assertThat(savedContent()).isEqualTo(logo);
	}

	static Stream<Named<byte[]>> tooManyPixels() {
		return Stream.of(
				Named.of("2001 de largura", LogoImages.png(2001, 1)),
				Named.of("2001 de altura", LogoImages.jpeg(1, 2001)),
				// No pixel at all: getting this message, and not "unreadable", shows nothing was decoded
				Named.of("só o cabeçalho, declarando 30000 x 30000", LogoImages.pngHeaderDeclaring(30_000, 30_000)));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("tooManyPixels")
	@DisplayName("L-6: Dado uma imagem acima do limite de dimensões, quando envia, então 400 sem decodificar e nada é gravado")
	void tooManyPixelsAreRefused(byte[] content) throws Exception {
		// Arrange
		MockHttpSession session = loggedInSession();
		Instant before = Instant.now();

		// Act
		ResultActions result = upload(session, content);

		// Assert
		assertFileRefused(result, TOO_MANY_PIXELS, before);
		assertThat(savedContent()).isNull();
	}

	static Stream<Named<byte[]>> unreadableImages() {
		byte[] png = LogoImages.png(64, 64);
		byte[] jpeg = LogoImages.jpeg(64, 64);
		return Stream.of(
				Named.of("PNG cortado no meio", LogoImages.cut(png, png.length / 2)),
				// ImageIO reads these two and only warns
				Named.of("JPEG sem os 2 bytes finais", LogoImages.cut(jpeg, jpeg.length - 2)),
				Named.of("JPEG sem os 20 bytes finais", LogoImages.cut(jpeg, jpeg.length - 20)),
				// The 8 bytes of the PNG signature, then zeros
				Named.of("assinatura de PNG e lixo", LogoImages.cut(LogoImages.cut(png, 8), 100)),
				// The 3 first bytes of a JPEG, then zeros
				Named.of("começo de JPEG e lixo", LogoImages.cut(LogoImages.cut(jpeg, 3), 100)),
				// The reader throws a RuntimeException here: it must be a 400, not a 500
				Named.of("JPEG colorido com perfil de cor cinza", LogoImages.jpegWithGrayColorProfile()));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("unreadableImages")
	@DisplayName("L-6: Dado um JPEG válido já salvo, quando envia uma imagem corrompida, truncada ou malformada, então 400 e o salvo continua")
	void unreadableImagesAreRefused(byte[] content) throws Exception {
		// Arrange: a normal JPEG made by ImageIO goes in, so "refuse on warning" does not refuse every JPEG
		MockHttpSession session = loggedInSession();
		byte[] valid = LogoImages.jpeg(64, 64);
		upload(session, valid).andExpect(status().isOk());
		Instant before = Instant.now();

		// Act
		ResultActions result = upload(session, content);

		// Assert
		assertFileRefused(result, UNREADABLE, before);
		assertThat(savedContent()).isEqualTo(valid);
	}

	@Test
	@DisplayName("L-7: Dado um logo salvo, quando envia outro, então substitui; um envio inválido depois não altera nada")
	void aSecondLogoReplacesAndARefusedOneChangesNothing() throws Exception {
		// Arrange
		MockHttpSession session = loggedInSession();
		upload(session, LogoImages.png(8, 8)).andExpect(status().isOk());
		byte[] second = LogoImages.jpeg(16, 16);

		// Act
		ResultActions replaced = upload(session, second);
		ResultActions refused = upload(session, "texto".getBytes(StandardCharsets.UTF_8));
		ResultActions received = get(PATH, session);

		// Assert
		replaced.andExpect(status().isOk());
		refused.andExpect(status().isBadRequest());
		assertDownload(received, "image/jpeg", second);
	}

	@Test
	@DisplayName("L-8: Dado um logo salvo, quando remove duas vezes, então 204 nas duas, o GET dá 404 e hasLogo é falso")
	void removingTwiceSucceeds() throws Exception {
		// Arrange
		MockHttpSession session = loggedInSession();
		upload(session, LogoImages.png(8, 8)).andExpect(status().isOk());

		// Act
		ResultActions first = remove(session);
		ResultActions second = remove(session);

		// Assert
		first.andExpect(status().isNoContent());
		second.andExpect(status().isNoContent());
		get(PATH, session).andExpect(status().isNotFound());
		get("/settings", session).andExpect(jsonPath("$.hasLogo").value(false));
		assertThat(savedContent()).isNull();
	}

	@Test
	@DisplayName("L-9: Dado um logo salvo, quando grava e lê os textos, então o logo continua e a imagem não é carregada")
	void theTextSettingsNeitherChangeNorLoadTheLogo() throws Exception {
		// Arrange
		MockHttpSession session = loggedInSession();
		byte[] logo = LogoImages.png(8, 8);
		upload(session, logo).andExpect(status().isOk());
		Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
		statistics.setStatisticsEnabled(true);
		try {
			statistics.clear();

			// Act
			ResultActions saved = mockMvc.perform(put("/settings").session(session)
					.cookie(new Cookie("XSRF-TOKEN", TOKEN)).header("X-XSRF-TOKEN", TOKEN)
					.contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Entidade Fictícia\"}"));
			ResultActions read = get("/settings", session);
			long loadedByTheSettings = statistics.getEntityStatistics(EntityLogo.class.getName()).getLoadCount();
			ResultActions download = get(PATH, session);
			long loadedByTheDownload = statistics.getEntityStatistics(EntityLogo.class.getName()).getLoadCount();

			// Assert
			saved.andExpect(status().isOk()).andExpect(jsonPath("$.hasLogo").value(true));
			read.andExpect(status().isOk()).andExpect(jsonPath("$.hasLogo").value(true));
			assertThat(loadedByTheSettings).isZero();
			// Shows the counter works: the download does load it
			assertThat(loadedByTheDownload).isEqualTo(1);
			assertDownload(download, "image/png", logo);
		} finally {
			statistics.setStatisticsEnabled(false);
		}
	}

	@Test
	@ExtendWith(OutputCaptureExtension.class)
	@DisplayName("L-10: Dado um nome de arquivo com caminho, quando envia, recusa e remove, então o nome e os bytes não aparecem no log")
	void neitherTheFileNameNorTheBytesReachTheLog(CapturedOutput output) throws Exception {
		// Arrange: a marker inside the file, after the end of the image
		MockHttpSession session = loggedInSession();
		String name = "../../segredo-qzxv.png";
		String marker = "MARCADOR-QZXV";
		byte[] image = LogoImages.png(8, 8);
		byte[] logo = LogoImages.cut(image, image.length + marker.length());
		System.arraycopy(marker.getBytes(StandardCharsets.US_ASCII), 0, logo, image.length, marker.length());

		// Act
		ResultActions accepted = upload(session, new MockMultipartFile("file", name, "image/png", logo));
		ResultActions refused = upload(session,
				new MockMultipartFile("file", name, "image/png", marker.getBytes(StandardCharsets.US_ASCII)));
		remove(session).andExpect(status().isNoContent());
		String text = new LogoDTO(logo, "image/png").toString();

		// Assert
		accepted.andExpect(status().isOk());
		refused.andExpect(status().isBadRequest());
		assertThat(refused.andReturn().getResponse().getContentAsString()).doesNotContain("segredo-qzxv", marker);
		// The bytes could show up as text, as a list of numbers or in Base64
		String numbers = Arrays.toString(LogoImages.cut(logo, 4)).replace("[", "").replace("]", "");
		String base64 = Base64.getEncoder().encodeToString(LogoImages.cut(logo, 12));
		assertThat(output.getAll()).contains("Logo updated", "Logo removed")
				.doesNotContain("segredo-qzxv", marker, numbers, base64);
		assertThat(text).isEqualTo("LogoDTO[hidden]");
	}
}
