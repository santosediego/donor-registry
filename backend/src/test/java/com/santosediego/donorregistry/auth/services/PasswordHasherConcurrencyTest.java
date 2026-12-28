package com.santosediego.donorregistry.auth.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.santosediego.donorregistry.auth.services.exceptions.PasswordHashBusyException;

/** The limit of password hashes running at once. The algorithm is held by the test: no sleeps. */
class PasswordHasherConcurrencyTest {

	private static final Duration SHORT_WAIT = Duration.ofMillis(50);
	private static final Duration LONG_WAIT = Duration.ofSeconds(30);

	/** A free algorithm: what is under test is the limit around it. */
	private static final PasswordEncoder PLAIN = new PasswordEncoder() {
		@Override
		public String encode(CharSequence rawPassword) {
			return "plain:" + rawPassword;
		}

		@Override
		public boolean matches(CharSequence rawPassword, String encodedPassword) {
			return encodedPassword.equals("plain:" + rawPassword);
		}
	};

	private final ControlledPasswordEncoder encoder = new ControlledPasswordEncoder(PLAIN);
	private final ExecutorService pool = Executors.newCachedThreadPool();

	@AfterEach
	void releaseEverything() throws Exception {
		encoder.release();
		pool.shutdownNow();
	}

	static Stream<Arguments> bothOperations() {
		return Stream.of(
				Arguments.of(Named.<Consumer<PasswordHasher>>of("hash", h -> h.hash("secret-password"))),
				Arguments.of(Named.<Consumer<PasswordHasher>>of("verificação",
						h -> h.matches("secret-password", "plain:secret-password"))));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("bothOperations")
	@DisplayName("Dado todas as vagas ocupadas, quando chega mais uma chamada, então falha com ocupado depois da espera e o algoritmo não roda para ela")
	void refusesWhenEverySlotIsTaken(Consumer<PasswordHasher> operation) throws Exception {
		// Arrange
		PasswordHasher hasher = encoder.hasher(2, SHORT_WAIT);
		encoder.occupy(hasher, 2);

		// Act
		Future<?> third = pool.submit(() -> operation.accept(hasher));
		Throwable thrown = catchThrowable(() -> third.get(5, TimeUnit.SECONDS));

		// Assert
		assertThat(thrown).hasCauseInstanceOf(PasswordHashBusyException.class);
		assertThat(encoder.calls()).isEqualTo(2);
	}

	@Test
	@DisplayName("Dado uma chamada esperando vaga, quando a vaga é liberada antes do fim da espera, então ela termina normalmente")
	void theWaitingCallRunsWhenASlotIsReleased() throws Exception {
		// Arrange
		PasswordHasher hasher = encoder.hasher(1, LONG_WAIT);
		encoder.occupy(hasher, 1);
		Future<String> waiting = pool.submit(() -> hasher.hash("secret-password"));
		await(() -> hasher.waiting() == 1 || waiting.isDone());

		// Act
		encoder.release();

		// Assert
		assertThat(waiting.get(5, TimeUnit.SECONDS)).isEqualTo("plain:secret-password");
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("bothOperations")
	@DisplayName("Dado que o algoritmo lança exceção, quando vem a chamada seguinte, então a vaga foi devolvida e ela passa")
	void theSlotIsReturnedWhenTheAlgorithmFails(Consumer<PasswordHasher> operation) {
		// Arrange
		PasswordHasher hasher = encoder.hasher(1, SHORT_WAIT);
		encoder.failNextCall(new IllegalArgumentException("algorithm failure"));
		assertThatThrownBy(() -> operation.accept(hasher)).hasMessage("algorithm failure");

		// Act
		Throwable thrown = catchThrowable(() -> operation.accept(hasher));

		// Assert
		assertThat(thrown).isNull();
		assertThat(hasher.freeSlots()).isEqualTo(1);
	}

	@Test
	@DisplayName("Dado 10 chamadas ao mesmo tempo, quando o limite é 2, então nunca rodam mais de 2")
	void neverRunsMoreThanTheLimit() throws Exception {
		// Arrange
		PasswordHasher hasher = encoder.hasher(2, LONG_WAIT);
		encoder.hold();
		List<Future<String>> calls = new ArrayList<>();

		// Act
		for (int i = 0; i < 10; i++) {
			calls.add(pool.submit(() -> hasher.hash("secret-password")));
		}
		await(() -> hasher.waiting() == 8);
		int insideWhileHeld = encoder.mostInside();
		encoder.release();
		for (Future<String> call : calls) {
			call.get(5, TimeUnit.SECONDS);
		}

		// Assert
		assertThat(insideWhileHeld).isEqualTo(2);
		assertThat(encoder.mostInside()).isEqualTo(2);
		assertThat(encoder.calls()).isEqualTo(10);
	}

	static Stream<Arguments> refusalsWithoutTheAlgorithm() {
		String tooLong = "a".repeat(PasswordHasher.MAX_LENGTH + 1);
		return Stream.of(refusal("senha nula", null, "hash"), refusal("senha vazia", "", "hash"),
				refusal("senha grande demais", tooLong, "hash"), refusal("hash ausente", "secret", null),
				refusal("hash ilegível", "secret", "not-a-hash"));
	}

	private static Arguments refusal(String name, String password, String hash) {
		return Arguments.of(Named.of(name, password), hash);
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("refusalsWithoutTheAlgorithm")
	@DisplayName("Dado todas as vagas ocupadas, quando a recusa não precisa do algoritmo, então responde como antes, sem esperar vaga")
	void cheapRefusalsDoNotTakeASlot(String password, String hash) throws Exception {
		// Arrange: the real Argon2, because it is what reads (and rejects) a stored hash
		ControlledPasswordEncoder argon2 = ControlledPasswordEncoder.argon2();
		PasswordHasher hasher = argon2.hasher(1, SHORT_WAIT);
		argon2.occupy(hasher, 1);
		try {
			// Act
			boolean matches = hasher.matches(password, hash);

			// Assert
			assertThat(matches).isFalse();
			if (password == null || password.isEmpty() || password.length() > PasswordHasher.MAX_LENGTH) {
				assertThatThrownBy(() -> hasher.hash(password)).isInstanceOf(IllegalArgumentException.class);
			}
		} finally {
			argon2.release();
		}
	}

	@Test
	@DisplayName("Dado uma thread esperando vaga, quando é interrompida, então recebe ocupado e mantém o sinal de interrupção")
	void interruptionIsBusyAndKeepsTheFlag() throws Exception {
		// Arrange
		PasswordHasher hasher = encoder.hasher(1, LONG_WAIT);
		encoder.occupy(hasher, 1);
		AtomicReference<Throwable> thrown = new AtomicReference<>();
		AtomicBoolean interrupted = new AtomicBoolean();
		Thread waiter = new Thread(() -> {
			thrown.set(catchThrowable(() -> hasher.hash("secret-password")));
			interrupted.set(Thread.currentThread().isInterrupted());
		});
		waiter.start();
		await(() -> hasher.waiting() == 1);

		// Act
		waiter.interrupt();
		waiter.join(5_000);

		// Assert
		assertThat(thrown.get()).isInstanceOf(PasswordHashBusyException.class);
		assertThat(interrupted).isTrue();
	}

	@ParameterizedTest(name = "{0} vaga(s), espera {1}")
	@CsvSource({ "0, PT3S", "-1, PT3S", "1, PT0S", "1, PT-1S" })
	@DisplayName("Dado uma configuração inválida, quando cria, então recusa dizendo qual propriedade corrigir")
	void invalidConfigurationIsRefused(int maxConcurrent, Duration maxWait) {
		// Act
		Throwable thrown = catchThrowable(() -> new PasswordHasher(maxConcurrent, maxWait));

		// Assert
		assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("app.password-hash.max-");
	}

	@Nested
	@ExtendWith(OutputCaptureExtension.class)
	class Warning {

		private static final String WARNING = "Password hashing is busy: ";

		@Test
		@DisplayName("Dado várias recusas, quando estão na mesma janela de 10 s, então há um só aviso, e o seguinte conta as que ficaram de fora, sem dados")
		void warnsAtMostOncePerInterval(CapturedOutput output) throws Exception {
			// Arrange
			AtomicLong now = new AtomicLong();
			PasswordHasher hasher = encoder.hasher(1, Duration.ofMillis(1), now::get);
			encoder.occupy(hasher, 1);

			// Act
			refused(hasher);
			refused(hasher);
			now.set(Duration.ofSeconds(10).toNanos() - 1);
			refused(hasher);
			now.set(Duration.ofSeconds(10).toNanos());
			refused(hasher);

			// Assert
			assertThat(output.getAll().lines().filter(line -> line.contains(WARNING))).satisfiesExactly(
					first -> assertThat(first).endsWith(WARNING + "1 request(s) refused since the last warning."),
					second -> assertThat(second).endsWith(WARNING + "3 request(s) refused since the last warning."));
			assertThat(output.getAll()).doesNotContain("secret-password");
		}

		private void refused(PasswordHasher hasher) {
			assertThatThrownBy(() -> hasher.hash("secret-password")).isInstanceOf(PasswordHashBusyException.class);
		}
	}

	/** Spins until the condition holds; gives up after 5 s, and the assertions that follow say what is wrong. */
	private static void await(BooleanSupplier condition) {
		long deadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
		while (!condition.getAsBoolean() && System.nanoTime() < deadline) {
			Thread.onSpinWait();
		}
	}
}
