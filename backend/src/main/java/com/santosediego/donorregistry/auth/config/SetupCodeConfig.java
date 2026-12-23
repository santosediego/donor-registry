package com.santosediego.donorregistry.auth.config;

import java.nio.file.Path;
import java.time.Clock;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

import com.santosediego.donorregistry.auth.repositories.UserAccountRepository;
import com.santosediego.donorregistry.auth.services.AttemptLimiter;
import com.santosediego.donorregistry.auth.services.ConfiguredSetupCode;
import com.santosediego.donorregistry.auth.services.SetupCodeFile;
import com.santosediego.donorregistry.auth.services.SetupCodeGenerator;
import com.santosediego.donorregistry.auth.services.SetupCodeVerifier;
import com.santosediego.donorregistry.auth.services.exceptions.InvalidSetupCodeException;

/** Builds the first use objects. Each one is a single instance, shared by whoever needs it. */
@Configuration(proxyBeanMethods = false)
public class SetupCodeConfig {

	private static final String DEFAULT_DATA_DIRECTORY = "data";

	// Built while the application starts, before it accepts requests: an invalid SETUP_CODE stops it
	@Bean
	ConfiguredSetupCode configuredSetupCode(Environment environment) {
		String value;
		try {
			value = environment.getProperty("app.setup-code.value");
		} catch (IllegalArgumentException e) {
			// A value with "${...}" fails here, and that message quotes the value: it is not passed on
			throw new InvalidSetupCodeException();
		}
		return ConfiguredSetupCode.from(value);
	}

	@Bean
	SetupCodeFile setupCodeFile(@Value("${app.data-dir}") String dataDirectory) {
		// APP_DATA_DIR set to nothing would otherwise mean the folder the application runs from
		return new SetupCodeFile(Path.of(dataDirectory.isBlank() ? DEFAULT_DATA_DIRECTORY : dataDirectory));
	}

	@Bean
	SetupCodeGenerator setupCodeGenerator() {
		return new SetupCodeGenerator();
	}

	@Bean
	SetupCodeVerifier setupCodeVerifier() {
		// The limiter belongs to the verifier: the login of a later part will have its own
		return new SetupCodeVerifier(new AttemptLimiter(Clock.systemUTC()));
	}

	// Turned off in the tests only. Off means no code is loaded, so every check answers Unavailable
	@Bean
	@ConditionalOnProperty(name = "app.setup-code.initialize-on-startup", havingValue = "true", matchIfMissing = true)
	SetupCodeStartupRunner setupCodeStartupRunner(UserAccountRepository accounts, ConfiguredSetupCode configured,
			SetupCodeFile file, SetupCodeGenerator generator, SetupCodeVerifier verifier) {
		return new SetupCodeStartupRunner(accounts, configured, file, generator, verifier);
	}
}
