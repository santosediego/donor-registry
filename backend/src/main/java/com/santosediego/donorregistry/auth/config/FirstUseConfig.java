package com.santosediego.donorregistry.auth.config;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.santosediego.donorregistry.auth.repositories.UserAccountRepository;
import com.santosediego.donorregistry.auth.services.FirstUseService;
import com.santosediego.donorregistry.auth.services.PasswordHasher;
import com.santosediego.donorregistry.auth.services.RecoveryCodeGenerator;
import com.santosediego.donorregistry.auth.services.SetupCodeFile;
import com.santosediego.donorregistry.auth.services.SetupCodeVerifier;
import com.santosediego.donorregistry.auth.services.UserAccountFactory;

/** Builds what the first use endpoints need. */
@Configuration(proxyBeanMethods = false)
public class FirstUseConfig {

	@Bean
	PasswordHasher passwordHasher(@Value("${app.password-hash.max-concurrent}") int maxConcurrent,
			@Value("${app.password-hash.max-wait}") Duration maxWait) {
		return new PasswordHasher(maxConcurrent, maxWait);
	}

	@Bean
	UserAccountFactory userAccountFactory(PasswordHasher passwordHasher) {
		return new UserAccountFactory(passwordHasher);
	}

	@Bean
	RecoveryCodeGenerator recoveryCodeGenerator() {
		return new RecoveryCodeGenerator();
	}

	@Bean
	FirstUseService firstUseService(UserAccountRepository accounts, SetupCodeVerifier verifier, SetupCodeFile file,
			UserAccountFactory factory, RecoveryCodeGenerator recoveryCodes, PasswordHasher passwordHasher) {
		return new FirstUseService(accounts, verifier, file, factory, recoveryCodes, passwordHasher);
	}
}
