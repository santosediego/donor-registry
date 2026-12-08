package com.santosediego.donorregistry.auth.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ChangePasswordRequestToStringTest {

	@Test
	@DisplayName("A-8: Dado um pedido de troca de senha preenchido, quando vira texto, então não mostra nenhuma das senhas")
	void toStringHidesTheValues() {
		// Arrange
		ChangePasswordRequest request = new ChangePasswordRequest();
		request.setCurrentPassword(UUID.randomUUID().toString());
		request.setNewPassword(UUID.randomUUID().toString());

		// Act
		String text = request.toString();

		// Assert
		assertThat(text).isEqualTo("ChangePasswordRequest[hidden]");
	}
}
