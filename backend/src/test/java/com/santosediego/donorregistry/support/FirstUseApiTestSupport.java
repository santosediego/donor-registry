package com.santosediego.donorregistry.support;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import com.santosediego.donorregistry.auth.repositories.UserAccountRepository;
import com.santosediego.donorregistry.auth.services.AttemptLimiter;
import com.santosediego.donorregistry.auth.services.SetupCode;
import com.santosediego.donorregistry.auth.services.SetupCodeCheck;
import com.santosediego.donorregistry.auth.services.SetupCodeFile;
import com.santosediego.donorregistry.auth.services.SetupCodeVerifier;

import tools.jackson.databind.json.JsonMapper;

/**
 * Base for the first use API tests: real application, H2 (profile test), real commits.
 * What it does for each test, so no test depends on another:
 * - the verifier of the application is replaced by one whose limiter uses a clock the test controls,
 *   and each test starts with a known code loaded and a counter at zero;
 * - the setup code file lives in a temporary folder of this test run, never in the project;
 * - the administrators (the H2 is shared with other test classes) are deleted before and after.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(FirstUseApiTestSupport.ClockConfig.class)
public abstract class FirstUseApiTestSupport {

	protected static final String SETUP = "/setup";

	// One for the whole test run: the configuration below and the tests must see the same clock
	private static final MutableClock CLOCK = new MutableClock();
	private static final Path DATA_DIRECTORY = createDataDirectory();

	protected final MockMvc mockMvc;
	protected final SetupCodeVerifier verifier;
	protected final UserAccountRepository accounts;
	protected final SetupCodeFile codeFile;
	private final JsonMapper jsonMapper;

	/** The code loaded in the verifier for this test: 8 characters, no hyphen. */
	protected final String code = TestSetupCodes.next();

	protected FirstUseApiTestSupport(MockMvc mockMvc, SetupCodeVerifier verifier, UserAccountRepository accounts,
			SetupCodeFile codeFile, JsonMapper jsonMapper) {
		this.mockMvc = mockMvc;
		this.verifier = verifier;
		this.accounts = accounts;
		this.codeFile = codeFile;
		this.jsonMapper = jsonMapper;
	}

	@TestConfiguration(proxyBeanMethods = false)
	static class ClockConfig {

		@Bean
		@Primary
		SetupCodeVerifier testSetupCodeVerifier() {
			return new SetupCodeVerifier(new AttemptLimiter(CLOCK));
		}
	}

	@DynamicPropertySource
	static void useTemporaryDataDirectory(DynamicPropertyRegistry registry) {
		registry.add("app.data-dir", DATA_DIRECTORY::toString);
	}

	@BeforeEach
	void startWithAKnownCodeAndNoAdministrator() {
		accounts.deleteAll();
		codeFile.delete();
		loadTheCode();
	}

	@AfterEach
	void leaveNothingBehind() {
		accounts.deleteAll();
		codeFile.delete();
		verifier.forget();
	}

	/** Loads this test's code and zeroes the counter: a right attempt clears it, once any lock has ended. */
	protected void loadTheCode() {
		verifier.use(SetupCode.parse(code).orElseThrow());
		CLOCK.advance(Duration.ofHours(2));
		if (!(verifier.check(code) instanceof SetupCodeCheck.Accepted)) {
			throw new IllegalStateException("The counter could not be reset.");
		}
	}

	protected void advanceClock(Duration duration) {
		CLOCK.advance(duration);
	}

	protected String json(Object body) {
		return jsonMapper.writeValueAsString(body);
	}

	protected Map<String, Object> verifyBody(String typedCode) {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("setupCode", typedCode);
		return body;
	}

	protected Map<String, Object> adminBody(String typedCode, String username, String password) {
		Map<String, Object> body = verifyBody(typedCode);
		body.put("username", username);
		body.put("password", password);
		return body;
	}

	protected ResultActions postJson(String path, String rawBody) throws Exception {
		return mockMvc.perform(MockMvcRequestBuilders.post(path).contentType(MediaType.APPLICATION_JSON)
				.content(rawBody));
	}

	protected ResultActions verify(String typedCode) throws Exception {
		return postJson(SETUP + "/code/verify", json(verifyBody(typedCode)));
	}

	protected ResultActions createAdmin(String typedCode, String username, String password) throws Exception {
		return postJson(SETUP + "/admin", json(adminBody(typedCode, username, password)));
	}

	/** A code of the right format that is not this test's code. */
	protected String wrongCode() {
		return TestSetupCodes.differingAt(code, 7);
	}

	private static Path createDataDirectory() {
		try {
			Path directory = Files.createTempDirectory("donor-registry-setup-test");
			directory.toFile().deleteOnExit();
			return directory;
		} catch (IOException e) {
			throw new IllegalStateException("Could not create the temporary data directory.", e);
		}
	}
}
