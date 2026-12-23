package com.santosediego.donorregistry.auth.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;

import com.santosediego.donorregistry.auth.services.AdminResetCommand;

@SpringBootTest
@ActiveProfiles("test")
class AdminResetConfigTest {

	@Autowired
	private ApplicationContext context;

	@Test
	@DisplayName("Dado o servidor web, quando sobe, então o comando de redefinição do administrador não existe nele")
	void theServerDoesNotHaveTheCommand() {
		// Arrange / Act
		String[] names = context.getBeanNamesForType(AdminResetCommand.class);

		// Assert
		assertThat(names).isEmpty();
	}
}
