package com.santosediego.donorregistry.auth.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.santosediego.donorregistry.auth.services.exceptions.InvalidCredentialsException;
import com.santosediego.donorregistry.support.LoginApiTestSupport;

/** Counts the hash verifications instead of timing them: a stopwatch would make the test unstable. */
class LoginServiceTest extends LoginApiTestSupport {

	private static final class CountingHasher extends PasswordHasher {

		private final List<String> verified = new ArrayList<>();

		@Override
		public boolean matches(String rawPassword, String passwordHash, Long accountId) {
			verified.add(passwordHash);
			return super.matches(rawPassword, passwordHash, accountId);
		}
	}

	private final CountingHasher hasher = new CountingHasher();

	private LoginService service() {
		return new LoginService(accounts, hasher, new LoginAttemptLimiter(Clock.systemUTC()));
	}

	@Test
	@DisplayName("Dado um usuário inexistente e uma senha errada, quando confere, então cada um verifica um hash Argon2 de mesmo custo")
	void unknownUserAlsoVerifiesAHash() {
		// Arrange
		LoginService service = service();

		// Act
		Throwable wrongPassword = catchThrowable(() -> service.authenticate(address, USERNAME, password + "x"));
		Throwable unknownUser = catchThrowable(() -> service.authenticate(address, "outra.pessoa", password));

		// Assert
		assertThat(wrongPassword).isInstanceOf(InvalidCredentialsException.class);
		assertThat(unknownUser).isInstanceOf(InvalidCredentialsException.class);
		assertThat(hasher.verified).hasSize(2);
		assertThat(parameters(hasher.verified.get(1))).isEqualTo(parameters(hasher.verified.get(0)));
	}

	// "$argon2id$v=19$m=..,t=..,p=..", without salt and hash
	private static String parameters(String hash) {
		return hash.substring(0, hash.lastIndexOf('$', hash.lastIndexOf('$') - 1));
	}
}
