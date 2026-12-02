package com.santosediego.donorregistry.auth.services;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.santosediego.donorregistry.auth.services.SetupCodeCheck.Accepted;
import com.santosediego.donorregistry.auth.services.SetupCodeCheck.Blocked;
import com.santosediego.donorregistry.auth.services.SetupCodeCheck.Rejected;
import com.santosediego.donorregistry.auth.services.SetupCodeCheck.Unavailable;
import com.santosediego.donorregistry.support.MutableClock;
import com.santosediego.donorregistry.support.TestSetupCodes;

class SetupCodeVerifierTest {

	private final String code = TestSetupCodes.next();
	private final String wrongCode = TestSetupCodes.differingAt(code, 7);
	private final SetupCodeVerifier verifier = new SetupCodeVerifier(new AttemptLimiter(new MutableClock()));

	private void loadTheCode() {
		verifier.use(SetupCode.parse(code).orElseThrow());
	}

	@Test
	@DisplayName("Dado o código carregado, quando confere o código certo, então aceita")
	void acceptsTheRightCode() {
		// Arrange
		loadTheCode();

		// Act
		SetupCodeCheck result = verifier.check(TestSetupCodes.hyphenated(code));

		// Assert
		assertThat(result).isEqualTo(new Accepted());
	}

	static Stream<Arguments> notTheCode() {
		return Stream.of(
			Arguments.of(Named.of("nulo", null)),
			Arguments.of(Named.of("vazio", "")),
			Arguments.of(Named.of("só espaços", "   ")),
			Arguments.of(Named.of("10 mil caracteres", "A".repeat(10_000))),
			Arguments.of(Named.of("formato errado", "###"))
		);
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("notTheCode")
	@DisplayName("Dado o código carregado, quando confere algo que não é o código, então conta como tentativa")
	void everythingThatIsNotTheCodeCounts(String typed) {
		// Arrange
		loadTheCode();

		// Act
		SetupCodeCheck result = verifier.check(typed);

		// Assert
		assertThat(result).isEqualTo(new Rejected(4));
	}

	// L-4. Two callers stand for the two first use operations of part 7.2b
	@Test
	@DisplayName("Dado dois caminhos que conferem o código, quando erram alternadamente, então os erros somam num contador só")
	void callersShareOneCounter() {
		// Arrange
		loadTheCode();
		Caller createAdministrator = new Caller(verifier);
		Caller restoreBackup = new Caller(verifier);

		// Act
		List<SetupCodeCheck> results = List.of(
				createAdministrator.send(wrongCode), restoreBackup.send(wrongCode),
				createAdministrator.send(wrongCode), restoreBackup.send(wrongCode),
				createAdministrator.send(wrongCode), restoreBackup.send(code));

		// Assert
		Blocked blocked = new Blocked(Duration.ofMinutes(5));
		assertThat(results).containsExactly(new Rejected(4), new Rejected(3), new Rejected(2), new Rejected(1),
				blocked, blocked);
	}

	@Test
	@DisplayName("Dado nenhum código carregado, quando confere, então responde indisponível")
	void isUnavailableWithoutACode() {
		// Arrange (nothing loaded)

		// Act
		SetupCodeCheck result = verifier.check(code);

		// Assert
		assertThat(result).isEqualTo(new Unavailable());
	}

	@Test
	@DisplayName("Dado tentativas feitas sem código carregado, quando o código é carregado e erra, então elas não foram contadas")
	void attemptsWithoutACodeAreNotCounted() {
		// Arrange
		for (int i = 0; i < 10; i++) {
			verifier.check(wrongCode);
		}
		loadTheCode();

		// Act
		SetupCodeCheck result = verifier.check(wrongCode);

		// Assert
		assertThat(result).isEqualTo(new Rejected(4));
	}

	private record Caller(SetupCodeVerifier verifier) {

		SetupCodeCheck send(String typed) {
			return verifier.check(typed);
		}
	}
}
