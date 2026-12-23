package com.santosediego.donorregistry.auth.config;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.web.context.SecurityContextRepository;

import com.santosediego.donorregistry.auth.repositories.UserAccountRepository;
import com.santosediego.donorregistry.auth.services.LoginAttemptLimiter;
import com.santosediego.donorregistry.auth.services.LoginService;
import com.santosediego.donorregistry.auth.services.LoginSessions;
import com.santosediego.donorregistry.auth.services.PasswordHasher;

/** Builds what login and logout need. */
@Configuration(proxyBeanMethods = false)
public class LoginConfig {

	@Bean
	LoginAttemptLimiter loginAttemptLimiter() {
		return new LoginAttemptLimiter(Clock.systemUTC());
	}

	@Bean
	LoginSessions loginSessions(SecurityContextRepository contexts) {
		return new LoginSessions(Clock.systemUTC(), contexts);
	}

	@Bean
	LoginService loginService(UserAccountRepository accounts, PasswordHasher passwordHasher,
			LoginAttemptLimiter limiter) {
		return new LoginService(accounts, passwordHasher, limiter);
	}
}
