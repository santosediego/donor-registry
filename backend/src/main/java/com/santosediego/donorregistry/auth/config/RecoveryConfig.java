package com.santosediego.donorregistry.auth.config;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.santosediego.donorregistry.auth.repositories.UserAccountRepository;
import com.santosediego.donorregistry.auth.services.PasswordHasher;
import com.santosediego.donorregistry.auth.services.RecoveryAttemptLimiter;
import com.santosediego.donorregistry.auth.services.RecoveryCodeGenerator;
import com.santosediego.donorregistry.auth.services.RecoveryService;

/** Builds what the password reset with the recovery code needs. Its limiter is not the login one. */
@Configuration(proxyBeanMethods = false)
public class RecoveryConfig {

	@Bean
	RecoveryAttemptLimiter recoveryAttemptLimiter() {
		return new RecoveryAttemptLimiter(Clock.systemUTC());
	}

	@Bean
	RecoveryService recoveryService(UserAccountRepository accounts, PasswordHasher passwordHasher,
			RecoveryAttemptLimiter limiter, RecoveryCodeGenerator generator) {
		return new RecoveryService(accounts, passwordHasher, limiter, generator);
	}
}
