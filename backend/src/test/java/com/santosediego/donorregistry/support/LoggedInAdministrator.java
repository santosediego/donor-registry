package com.santosediego.donorregistry.support;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import java.util.List;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * Makes every MockMvc request of a test class come from the logged in administrator, without going
 * through the Argon2 login (slow, and not what these tests are about). It builds the SAME
 * Authentication the login stores (see LoginSessions.start): the account id, no password, no roles.
 * It also adds the CSRF token. The real login is still proved end to end by the login tests.
 */
@TestConfiguration(proxyBeanMethods = false)
public class LoggedInAdministrator {

	public static final Long ACCOUNT_ID = 1L;

	/** The same Authentication the login produces. */
	public static Authentication loginAuthentication(Long accountId) {
		return UsernamePasswordAuthenticationToken.authenticated(accountId, null, List.of());
	}

	/** For the few requests that must be logged in while the rest of the test is not. */
	public static RequestPostProcessor loggedIn() {
		return authentication(loginAuthentication(ACCOUNT_ID));
	}

	@Bean
	MockMvcBuilderCustomizer loggedInAdministratorCustomizer() {
		return builder -> builder.defaultRequest(get("/").with(loggedIn()).with(csrf().asHeader()));
	}
}
