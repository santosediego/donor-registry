package com.santosediego.donorregistry.auth.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.santosediego.donorregistry.auth.entities.UserAccount;
import com.santosediego.donorregistry.auth.services.exceptions.InvalidAccountDataException;
import com.santosediego.donorregistry.support.TestPasswords;

class UserAccountFactoryTest {

	private final PasswordHasher hasher = new PasswordHasher();
	private final UserAccountFactory factory = new UserAccountFactory(hasher);

	@ParameterizedTest(name = "[{0}]")
	@ValueSource(strings = { "admin.teste", "Admin.Teste", "ADMIN.TESTE" })
	@DisplayName("Dado o mesmo nome de usuário com caixa diferente, quando cria a conta, então o nome guardado é o mesmo")
	void usernameWithDifferentCaseIsTheSameUser(String typedUsername) {
		// Arrange
		String password = TestPasswords.next();

		// Act
		UserAccount account = factory.newAccount(typedUsername, password);

		// Assert
		assertThat(account.getUsername()).isEqualTo("admin.teste");
	}

	static Stream<Arguments> passwordBreakingEachRule() {
		return Stream.of(
				Arguments.of("curta demais", "curta-demais", "admin.teste"),
				Arguments.of("longa demais", "ab".repeat(65), "admin.teste"),
				Arguments.of("espaço na ponta", " senha com espaço na ponta ", "admin.teste"),
				Arguments.of("caractere de controle", "senha com\ttabulação no meio", "admin.teste"),
				Arguments.of("caractere repetido", "x".repeat(20), "admin.teste"),
				Arguments.of("igual ao usuário", "administrador.teste", "administrador.teste"));
	}

	@ParameterizedTest(name = "regra: {0}")
	@MethodSource("passwordBreakingEachRule")
	@DisplayName("Dado uma senha que quebra uma regra da política, quando cria a conta, então o erro não repete a senha digitada")
	void errorNeverRepeatsThePassword(String rule, String password, String username) {
		// Arrange
		String typed = password.strip();

		// Act
		InvalidAccountDataException thrown = catchThrowableOfType(InvalidAccountDataException.class,
				() -> factory.newAccount(username, password));

		// Assert
		assertThat(thrown).isNotNull();
		assertThat(thrown.getMessage()).doesNotContain(typed);
		assertThat(thrown.getErrors()).isNotEmpty()
				.allSatisfy(error -> assertThat(error).doesNotContain(typed));
		// The username is only checked when it differs from the password (the "same as username" rule
		// has to mention the rule, not the value)
		if (!username.equals(password)) {
			assertThat(thrown.getMessage()).doesNotContain(username);
			assertThat(thrown.getErrors()).allSatisfy(error -> assertThat(error).doesNotContain(username));
		}
	}

	@Test
	@DisplayName("Dado uma senha igual ao nome de usuário, quando cria a conta, então recusa")
	void refusesPasswordEqualToTheUsername() {
		// Arrange
		String username = "administrador.teste";

		// Act
		InvalidAccountDataException thrown = catchThrowableOfType(InvalidAccountDataException.class,
				() -> factory.newAccount(username, username));

		// Assert
		assertThat(thrown).isNotNull();
		assertThat(thrown.getErrors()).containsExactly("A senha não pode ser igual ao nome de usuário.");
	}
}
