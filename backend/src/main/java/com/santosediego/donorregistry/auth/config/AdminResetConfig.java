package com.santosediego.donorregistry.auth.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnNotWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.santosediego.donorregistry.auth.repositories.UserAccountRepository;
import com.santosediego.donorregistry.auth.services.AdminResetCommand;
import com.santosediego.donorregistry.auth.services.AdminTerminal;
import com.santosediego.donorregistry.auth.services.PasswordHasher;
import com.santosediego.donorregistry.auth.services.RecoveryCodeGenerator;

/**
 * The administrator reset command exists only in a process without a web server (the one the
 * command starts), so a running server never has it. The terminal is given by whoever starts that process.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnNotWebApplication
public class AdminResetConfig {

	// Without a terminal there is no command (some tests start the application without a web server)
	@Bean
	@ConditionalOnBean(AdminTerminal.class)
	AdminResetCommand adminResetCommand(UserAccountRepository accounts, PasswordHasher passwordHasher,
			RecoveryCodeGenerator generator, AdminTerminal terminal) {
		return new AdminResetCommand(accounts, passwordHasher, generator, terminal);
	}
}
