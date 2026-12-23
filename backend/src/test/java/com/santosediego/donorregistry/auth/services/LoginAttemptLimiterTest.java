package com.santosediego.donorregistry.auth.services;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.santosediego.donorregistry.auth.services.exceptions.InvalidCredentialsException;
import com.santosediego.donorregistry.auth.services.exceptions.LoginBlockedException;
import com.santosediego.donorregistry.support.MutableClock;

class LoginAttemptLimiterTest {

	private static final String ADDRESS = "192.0.2.1";

	private final MutableClock clock = new MutableClock();

	// "ok", "wrong" or the lock in minutes
	private static String attempt(LoginAttemptLimiter limiter, String address, boolean right) {
		try {
			return limiter.attempt(address, () -> right ? Optional.of("ok") : Optional.empty());
		} catch (InvalidCredentialsException e) {
			return "wrong";
		} catch (LoginBlockedException e) {
			return "blocked " + e.getRetryAfter().toMinutes();
		}
	}

	private static String fail(LoginAttemptLimiter limiter, String address, int times) {
		String last = null;
		for (int i = 0; i < times; i++) {
			last = attempt(limiter, address, false);
		}
		return last;
	}

	@Test
	@DisplayName("Dado bloqueios seguidos, quando cada um termina e há mais 5 erros, então dura 1, 2, 4, 8, 15 e 15 minutos")
	void lockDoublesUpToFifteenMinutes() {
		// Arrange
		LoginAttemptLimiter limiter = new LoginAttemptLimiter(clock);
		List<String> locks = new ArrayList<>();

		// Act
		for (int i = 0; i < 6; i++) {
			locks.add(fail(limiter, ADDRESS, 5));
			clock.advance(Duration.ofMinutes(15));
		}

		// Assert
		assertThat(locks).containsExactly("blocked 1", "blocked 2", "blocked 4", "blocked 8", "blocked 15",
				"blocked 15");
	}

	@Test
	@DisplayName("Dado um bloqueio antigo e um login certo, quando bloqueia de novo, então volta a 1 minuto")
	void successRestartsTheLockDuration() {
		// Arrange
		LoginAttemptLimiter limiter = new LoginAttemptLimiter(clock);
		fail(limiter, ADDRESS, 5);
		clock.advance(Duration.ofMinutes(1));
		attempt(limiter, ADDRESS, true);

		// Act
		String lock = fail(limiter, ADDRESS, 5);

		// Assert
		assertThat(lock).isEqualTo("blocked 1");
	}

	@Test
	@DisplayName("Dado 4 erros parados há 24 horas, quando erra de novo, então a contagem recomeçou")
	void idleAddressIsForgotten() {
		// Arrange
		LoginAttemptLimiter limiter = new LoginAttemptLimiter(clock);
		fail(limiter, ADDRESS, 4);
		clock.advance(Duration.ofHours(24));

		// Act
		String result = attempt(limiter, ADDRESS, false);

		// Assert
		assertThat(result).isEqualTo("wrong");
	}

	@Test
	@DisplayName("Dado 50 tentativas simultâneas do mesmo endereço, quando chegam juntas, então exatamente 5 são conferidas")
	void onlyFiveSimultaneousAttemptsAreChecked() throws Exception {
		// Arrange
		LoginAttemptLimiter limiter = new LoginAttemptLimiter(clock);
		AtomicInteger checks = new AtomicInteger();
		Callable<Object> task = () -> {
			try {
				return limiter.attempt(ADDRESS, () -> {
					checks.incrementAndGet();
					pause(); // long enough for the other threads to arrive
					return Optional.empty();
				});
			} catch (InvalidCredentialsException | LoginBlockedException e) {
				return e;
			}
		};
		List<Callable<Object>> tasks = new ArrayList<>();
		for (int i = 0; i < 50; i++) {
			tasks.add(task);
		}

		// Act
		try (var executor = Executors.newFixedThreadPool(50)) {
			executor.invokeAll(tasks);
		}

		// Assert
		assertThat(checks).hasValue(5);
	}

	@Test
	@DisplayName("Dado o teto cheio com um endereço bloqueado, quando chega um novo, então sai o não bloqueado e o bloqueado fica")
	void blockedAddressIsNeverDropped() {
		// Arrange
		LoginAttemptLimiter limiter = new LoginAttemptLimiter(clock, 2);
		fail(limiter, "192.0.2.1", 5); // blocked, and the oldest
		clock.advance(Duration.ofSeconds(1));
		fail(limiter, "192.0.2.2", 4);

		// Act
		attempt(limiter, "192.0.2.3", false);

		// Assert
		assertThat(attempt(limiter, "192.0.2.1", true)).startsWith("blocked");
		assertThat(attempt(limiter, "192.0.2.2", false)).isEqualTo("wrong"); // was dropped: counting again
	}

	@Test
	@DisplayName("Dado o teto cheio só de bloqueados, quando chega um endereço novo, então é conferido sem ser contado")
	void newAddressIsNotCountedWhenEverySlotIsBlocked() {
		// Arrange
		LoginAttemptLimiter limiter = new LoginAttemptLimiter(clock, 1);
		fail(limiter, "192.0.2.1", 5);

		// Act
		String failures = fail(limiter, "192.0.2.2", 20);
		String success = attempt(limiter, "192.0.2.2", true);

		// Assert
		assertThat(failures).isEqualTo("wrong");
		assertThat(success).isEqualTo("ok");
		assertThat(attempt(limiter, "192.0.2.1", true)).startsWith("blocked");
	}

	private static void pause() {
		try {
			Thread.sleep(20);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}
}
