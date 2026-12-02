package com.santosediego.donorregistry.auth.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.santosediego.donorregistry.auth.repositories.UserAccountRepository;
import com.santosediego.donorregistry.auth.services.FirstUseService;
import com.santosediego.donorregistry.auth.services.PasswordHasher;
import com.santosediego.donorregistry.auth.services.SetupCodeFile;
import com.santosediego.donorregistry.auth.services.SetupCodeVerifier;
import com.santosediego.donorregistry.auth.services.UserAccountFactory;

/** Builds what the first use endpoints need. */
@Configuration(proxyBeanMethods = false)
public class FirstUseConfig {

	@Bean
	PasswordHasher passwordHasher() {
		return new PasswordHasher();
	}

	@Bean
	UserAccountFactory userAccountFactory(PasswordHasher passwordHasher) {
		return new UserAccountFactory(passwordHasher);
	}

	@Bean
	FirstUseService firstUseService(UserAccountRepository accounts, SetupCodeVerifier verifier, SetupCodeFile file,
			UserAccountFactory factory) {
		return new FirstUseService(accounts, verifier, file, factory);
	}
}
