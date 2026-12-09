package com.santosediego.donorregistry.auth.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.santosediego.donorregistry.support.TestPasswords;

class RecoveryDtosToStringTest {

	private static final String CODE = "K7QM-0XD2-1TWP-HN1R";

	@Test
	@DisplayName("K-3: Dado o pedido de redefinir e as respostas que entregam um código de recuperação, quando viram texto, então não mostram o código nem a senha")
	void toStringHidesTheCodeAndThePassword() {
		// Arrange
		String password = TestPasswords.next();
		RecoveryRequest request = new RecoveryRequest();
		request.setRecoveryCode(CODE);
		request.setNewPassword(password);
		RecoveryCodeDTO reset = new RecoveryCodeDTO(CODE);
		AdminCreatedDTO created = new AdminCreatedDTO(7L, CODE);

		// Act
		List<String> texts = List.of(request.toString(), reset.toString(), created.toString());

		// Assert
		assertThat(texts).containsExactly("RecoveryRequest[hidden]", "RecoveryCodeDTO[hidden]", "AdminCreatedDTO[id=7]");
		assertThat(String.join(" ", texts)).doesNotContain(CODE).doesNotContain(CODE.replace("-", ""))
				.doesNotContain(password);
	}
}
