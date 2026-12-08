package com.santosediego.donorregistry.support;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import com.santosediego.donorregistry.auth.repositories.UserAccountRepository;
import com.santosediego.donorregistry.auth.services.LoginAttemptLimiter;
import com.santosediego.donorregistry.auth.services.LoginSessions;
import com.santosediego.donorregistry.auth.services.RecoveryAttemptLimiter;
import com.santosediego.donorregistry.auth.services.UserAccountFactory;

import tools.jackson.databind.json.JsonMapper;

/**
 * Base for the login tests: real application, H2 (profile test), real commits.
 * - the limiters (login and recovery code) and the sessions use a clock the test controls;
 * - each test creates its own administrator and deletes it afterwards (the H2 is shared);
 * - each request comes from an address no other test uses, so no counter is shared.
 */
@SpringBootTest
// No printing on failure: it would put a request body in the captured output of the next test
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@ActiveProfiles("test")
@Import(LoginApiTestSupport.ClockConfig.class)
public abstract class LoginApiTestSupport {

	protected static final MutableClock CLOCK = new MutableClock();
	protected static final String USERNAME = "admin.teste";

	private static final AtomicInteger ADDRESSES = new AtomicInteger();

	@Autowired
	protected MockMvc mockMvc;
	@Autowired
	protected UserAccountRepository accounts;
	@Autowired
	protected UserAccountFactory factory;
	@Autowired
	private JsonMapper jsonMapper;

	protected final String password = TestPasswords.next();
	protected final String address = newAddress();
	protected Long adminId;

	@TestConfiguration(proxyBeanMethods = false)
	public static class ClockConfig {

		@Bean
		@Primary
		LoginAttemptLimiter testLoginAttemptLimiter() {
			return new LoginAttemptLimiter(CLOCK);
		}

		@Bean
		@Primary
		RecoveryAttemptLimiter testRecoveryAttemptLimiter() {
			return new RecoveryAttemptLimiter(CLOCK);
		}

		@Bean
		@Primary
		LoginSessions testLoginSessions(SecurityContextRepository contexts) {
			return new LoginSessions(CLOCK, contexts);
		}
	}

	@BeforeEach
	void createTheAdministrator() {
		accounts.deleteAll();
		CLOCK.advance(Duration.ofHours(25)); // every counter left by an earlier test is now idle
		adminId = saveAdministrator(password);
	}

	@AfterEach
	void deleteTheAdministrator() {
		accounts.deleteAll();
	}

	protected Long saveAdministrator(String rawPassword) {
		accounts.deleteAll();
		return accounts.saveAndFlush(factory.newAccount(USERNAME, rawPassword)).getId();
	}

	protected static String newAddress() {
		int n = ADDRESSES.incrementAndGet();
		return "10.20." + (n / 250) + "." + (n % 250 + 1);
	}

	protected String loginBody(String username, String rawPassword) {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("username", username);
		body.put("password", rawPassword);
		return jsonMapper.writeValueAsString(body);
	}

	protected static MockHttpServletRequestBuilder from(MockHttpServletRequestBuilder builder, String remoteAddress) {
		return builder.with(request -> {
			request.setRemoteAddr(remoteAddress);
			return request;
		});
	}

	protected ResultActions postLogin(String remoteAddress, String rawBody, MockHttpSession session) throws Exception {
		MockHttpServletRequestBuilder builder = MockMvcRequestBuilders.post("/auth/login")
				.contentType(MediaType.APPLICATION_JSON).content(rawBody);
		if (session != null) {
			builder.session(session);
		}
		return mockMvc.perform(from(builder, remoteAddress));
	}

	protected ResultActions login(String remoteAddress, String username, String rawPassword) throws Exception {
		return postLogin(remoteAddress, loginBody(username, rawPassword), null);
	}

	protected int loginStatus(String remoteAddress, String username, String rawPassword) throws Exception {
		return login(remoteAddress, username, rawPassword).andReturn().getResponse().getStatus();
	}

	/** Logs in and returns the session created for it. */
	protected MockHttpSession loggedInSession() throws Exception {
		return (MockHttpSession) login(address, USERNAME, password).andReturn().getRequest().getSession(false);
	}

	protected ResultActions get(String path, MockHttpSession session) throws Exception {
		return mockMvc.perform(MockMvcRequestBuilders.get(path).session(session));
	}
}
