package com.santosediego.donorregistry.auth.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.santosediego.donorregistry.auth.repositories.UserAccountRepository;
import com.santosediego.donorregistry.auth.services.FirstUseService;
import com.santosediego.donorregistry.auth.services.SetupCodeVerifier;

/** Builds what the first use endpoints need. */
@Configuration(proxyBeanMethods = false)
public class FirstUseConfig {

	@Bean
	FirstUseService firstUseService(UserAccountRepository accounts, SetupCodeVerifier verifier) {
		return new FirstUseService(accounts, verifier);
	}
}
