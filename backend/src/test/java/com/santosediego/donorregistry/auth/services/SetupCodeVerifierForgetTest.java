package com.santosediego.donorregistry.auth.services;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.santosediego.donorregistry.support.MutableClock;
import com.santosediego.donorregistry.support.TestSetupCodes;

class SetupCodeVerifierForgetTest {

	private final String code = TestSetupCodes.next();
	private final SetupCodeVerifier verifier = new SetupCodeVerifier(new AttemptLimiter(new MutableClock()));

	@Test
	@DisplayName("Dado o código carregado, quando o verificador esquece, então nem o código certo é aceito: tudo é Unavailable")
	void forgottenCodeIsUnavailable() {
		// Arrange
		verifier.use(SetupCode.parse(code).orElseThrow());

		// Act
		verifier.forget();

		// Assert
		assertThat(verifier.check(code)).isEqualTo(new SetupCodeCheck.Unavailable());
		assertThat(verifier.check("")).isEqualTo(new SetupCodeCheck.Unavailable());
	}

	@Test
	@DisplayName("Dado o código esquecido, quando confere códigos errados, então nada é contado")
	void forgettingStopsCounting() {
		// Arrange
		verifier.use(SetupCode.parse(code).orElseThrow());
		verifier.forget();

		// Act
		for (int i = 0; i < 10; i++) {
			verifier.check(TestSetupCodes.differingAt(code, 7));
		}
		verifier.use(SetupCode.parse(code).orElseThrow());

		// Assert
		assertThat(verifier.check(TestSetupCodes.differingAt(code, 7))).isEqualTo(new SetupCodeCheck.Rejected(4));
	}
}
