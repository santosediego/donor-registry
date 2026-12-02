package com.santosediego.donorregistry.auth.dto;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.santosediego.donorregistry.support.TestPasswords;
import com.santosediego.donorregistry.support.TestSetupCodes;

class SetupRequestsToStringTest {

	@Test
	@DisplayName("Dado um pedido de criar o administrador preenchido, quando vira texto, então não mostra código, usuário nem senha")
	void adminRequestToStringHidesEverything() {
		// Arrange
		String code = TestSetupCodes.next();
		String password = TestPasswords.next();
		SetupAdminRequest request = new SetupAdminRequest();
		request.setSetupCode(code);
		request.setUsername("admin.teste");
		request.setPassword(password);

		// Act
		String text = request.toString();

		// Assert
		assertThat(text).isEqualTo("SetupAdminRequest[hidden]").doesNotContain(code).doesNotContain("admin.teste")
				.doesNotContain(password);
	}

	@Test
	@DisplayName("Dado um pedido de conferir o código preenchido, quando vira texto, então não mostra o código")
	void codeRequestToStringHidesTheCode() {
		// Arrange
		String code = TestSetupCodes.next();
		SetupCodeRequest request = new SetupCodeRequest();
		request.setSetupCode(code);

		// Act
		String text = request.toString();

		// Assert
		assertThat(text).isEqualTo("SetupCodeRequest[hidden]").doesNotContain(code);
	}
}
