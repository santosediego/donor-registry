package com.santosediego.donorregistry.auth.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.time.Duration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import com.santosediego.donorregistry.DonorRegistryApplication;

/** The application.properties values reach the hasher of the application. */
class PasswordHashSettingsTest {

	@Nested
	@SpringBootTest
	@ActiveProfiles("test")
	class Defaults {

		@Autowired
		private PasswordHasher hasher;

		@Test
		@DisplayName("Dado nenhuma configuração própria, quando a aplicação sobe, então são 2 vagas e 3 s de espera")
		void twoSlotsAndThreeSeconds() {
			// Assert
			assertThat(hasher.freeSlots()).isEqualTo(2);
			assertThat(hasher.maxWait()).isEqualTo(Duration.ofSeconds(3));
		}
	}

	@Nested
	@SpringBootTest
	@ActiveProfiles("test")
	@TestPropertySource(properties = { "app.password-hash.max-concurrent=5", "app.password-hash.max-wait=7s" })
	class Configured {

		@Autowired
		private PasswordHasher hasher;

		@Test
		@DisplayName("Dado outros valores nas propriedades, quando a aplicação sobe, então o hasher usa esses")
		void usesTheProperties() {
			// Assert
			assertThat(hasher.freeSlots()).isEqualTo(5);
			assertThat(hasher.maxWait()).isEqualTo(Duration.ofSeconds(7));
		}
	}

	@Test
	@DisplayName("Dado zero vagas nas propriedades, quando a aplicação sobe, então ela não sobe e diz qual propriedade corrigir")
	void anInvalidValueStopsTheStartup() {
		// Arrange
		SpringApplicationBuilder application = new SpringApplicationBuilder(DonorRegistryApplication.class)
				.web(WebApplicationType.NONE);

		// Act
		Throwable thrown = catchThrowable(() -> application
				.run("--spring.profiles.active=test", "--app.password-hash.max-concurrent=0",
						"--app.setup-code.initialize-on-startup=false")
				.close());

		// Assert
		assertThat(thrown).hasRootCauseMessage("app.password-hash.max-concurrent inválido: use 1 ou mais.");
	}
}
