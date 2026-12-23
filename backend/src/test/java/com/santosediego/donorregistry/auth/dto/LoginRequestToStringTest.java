package com.santosediego.donorregistry.auth.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class LoginRequestToStringTest {

	@Test
	@DisplayName("Dado um pedido de login preenchido, quando vira texto, então não mostra usuário nem senha")
	void toStringHidesTheValues() {
		// Arrange
		LoginRequest request = new LoginRequest();
		request.setUsername("admin.teste");
		request.setPassword(UUID.randomUUID().toString());

		// Act
		String text = request.toString();

		// Assert
		assertThat(text).isEqualTo("LoginRequest[hidden]");
	}
}
