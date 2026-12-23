package com.santosediego.donorregistry.auth.services.exceptions;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class InvalidAccountDataExceptionTest {

	@Test
	@DisplayName("Dado erros de usuário e de senha, quando monta a exceção, então guarda cada grupo à parte e getErrors junta os dois, usuário primeiro")
	void keepsErrorsApartAndJoinsThemInOrder() {
		// Arrange
		List<String> usernameErrors = List.of("erro do usuário");
		List<String> passwordErrors = List.of("erro da senha 1", "erro da senha 2");

		// Act
		InvalidAccountDataException exception = new InvalidAccountDataException(usernameErrors, passwordErrors);

		// Assert
		assertThat(exception.getUsernameErrors()).containsExactly("erro do usuário");
		assertThat(exception.getPasswordErrors()).containsExactly("erro da senha 1", "erro da senha 2");
		assertThat(exception.getErrors()).containsExactly("erro do usuário", "erro da senha 1", "erro da senha 2");
		assertThat(exception.getMessage())
				.isEqualTo("Dados da conta inválidos. erro do usuário erro da senha 1 erro da senha 2");
	}
}
