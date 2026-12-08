package com.santosediego.donorregistry.auth.config;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.santosediego.donorregistry.auth.repositories.UserAccountRepository;
import com.santosediego.donorregistry.auth.services.PasswordChangeAttemptLimiter;
import com.santosediego.donorregistry.auth.services.PasswordChangeService;
import com.santosediego.donorregistry.auth.services.PasswordHasher;
import com.santosediego.donorregistry.auth.services.SessionPasswordStamps;

/** Builds what the password change and the session stamps need. Its limiter is not the login one. */
@Configuration(proxyBeanMethods = false)
public class PasswordChangeConfig {

	@Bean
	PasswordChangeAttemptLimiter passwordChangeAttemptLimiter() {
		return new PasswordChangeAttemptLimiter(Clock.systemUTC());
	}

	@Bean
	PasswordChangeService passwordChangeService(UserAccountRepository accounts, PasswordHasher passwordHasher,
			PasswordChangeAttemptLimiter limiter) {
		return new PasswordChangeService(accounts, passwordHasher, limiter);
	}

	@Bean
	SessionPasswordStamps sessionPasswordStamps(UserAccountRepository accounts) {
		return new SessionPasswordStamps(accounts);
	}
}
