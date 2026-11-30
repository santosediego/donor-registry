package com.santosediego.donorregistry.auth.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.santosediego.donorregistry.auth.services.SetupCodeCheck.Accepted;
import com.santosediego.donorregistry.auth.services.SetupCodeCheck.Blocked;
import com.santosediego.donorregistry.auth.services.SetupCodeCheck.Rejected;
import com.santosediego.donorregistry.support.MutableClock;

/** Each test has its own limiter and its own clock: no state goes from one test to another. */
class AttemptLimiterTest {

	private final MutableClock clock = new MutableClock();
	private final AttemptLimiter limiter = new AttemptLimiter(clock);

	private SetupCodeCheck wrong() {
		return limiter.attempt(() -> false);
	}

	private SetupCodeCheck right() {
		return limiter.attempt(() -> true);
	}

	private List<SetupCodeCheck> wrongTimes(int times) {
		return Stream.generate(this::wrong).limit(times).toList();
	}

	/** Fails until blocked and returns the result of the attempt that started the lock. */
	private SetupCodeCheck failUntilBlocked() {
		return wrongTimes(5).getLast();
	}

	// L-1
	@Test
	@DisplayName("Dado nenhuma tentativa, quando erra 5 vezes, então avisa as que restam e o 5º erro já bloqueia por 5 minutos")
	void blocksOnTheFifthWrongAttempt() {
		// Arrange (new limiter)

		// Act
		List<SetupCodeCheck> results = wrongTimes(5);

		// Assert
		assertThat(results).containsExactly(new Rejected(4), new Rejected(3), new Rejected(2), new Rejected(1),
				new Blocked(Duration.ofMinutes(5)));
	}

	// L-1
	@Test
	@DisplayName("Dado um bloqueio em andamento, quando tenta de novo, então recusa como bloqueado informando o tempo restante")
	void refusesWhileBlockedWithTheRemainingTime() {
		// Arrange
		failUntilBlocked();
		clock.advance(Duration.ofMinutes(1));

		// Act
		SetupCodeCheck sixth = wrong();

		// Assert
		assertThat(sixth).isEqualTo(new Blocked(Duration.ofMinutes(4)));
	}

	// L-1
	@Test
	@DisplayName("Dado tentativas durante o bloqueio, quando o prazo original acaba, então elas não o estenderam nem contaram")
	void attemptsWhileBlockedDoNotExtendTheLockNorCount() {
		// Arrange
		failUntilBlocked();
		clock.advance(Duration.ofMinutes(4));
		wrongTimes(20);
		clock.advance(Duration.ofMinutes(1));

		// Act
		SetupCodeCheck afterTheLock = wrong();

		// Assert
		assertThat(afterTheLock).isEqualTo(new Rejected(4));
	}

	// L-2
	@Test
	@DisplayName("Dado um bloqueio em andamento, quando tenta o código certo, então recusa sem nem conferir o código")
	void refusesTheRightCodeWhileBlocked() {
		// Arrange
		failUntilBlocked();
		AtomicInteger checks = new AtomicInteger();

		// Act
		SetupCodeCheck result = limiter.attempt(() -> {
			checks.incrementAndGet();
			return true;
		});

		// Assert
		assertThat(result).isEqualTo(new Blocked(Duration.ofMinutes(5)));
		assertThat(checks).hasValue(0);
	}

	// L-3
	@Test
	@DisplayName("Dado um bloqueio de 5 minutos, quando falta 1 milissegundo, então ainda está bloqueado")
	void staysBlockedUntilTheLastInstant() {
		// Arrange
		failUntilBlocked();
		clock.advance(Duration.ofMinutes(5).minusMillis(1));

		// Act
		SetupCodeCheck result = right();

		// Assert
		assertThat(result).isEqualTo(new Blocked(Duration.ofMillis(1)));
	}

	// L-3
	@Test
	@DisplayName("Dado um bloqueio de 5 minutos, quando o prazo acaba, então voltam as 5 tentativas")
	void givesFiveNewAttemptsWhenTheLockEnds() {
		// Arrange
		failUntilBlocked();
		clock.advance(Duration.ofMinutes(5));

		// Act
		List<SetupCodeCheck> results = wrongTimes(4);

		// Assert
		assertThat(results).containsExactly(new Rejected(4), new Rejected(3), new Rejected(2), new Rejected(1));
	}

	// L-3
	@Test
	@DisplayName("Dado bloqueios em sequência, quando cada um acaba e erra de novo, então a duração dobra até o teto de 1 hora")
	void doublesEachNewLockUpToOneHour() {
		// Arrange
		List<Duration> locks = new ArrayList<>();

		// Act
		for (int i = 0; i < 7; i++) {
			Duration lock = ((Blocked) failUntilBlocked()).retryAfter();
			locks.add(lock);
			clock.advance(lock);
		}

		// Assert
		assertThat(locks).extracting(Duration::toMinutes).containsExactly(5L, 10L, 20L, 40L, 60L, 60L, 60L);
	}

	// L-5
	@Test
	@DisplayName("Dado 4 erros, quando acerta antes do limite, então a contagem zera")
	void rightAttemptResetsTheCount() {
		// Arrange
		wrongTimes(4);

		// Act
		SetupCodeCheck accepted = right();
		SetupCodeCheck next = wrong();

		// Assert
		assertThat(accepted).isEqualTo(new Accepted());
		assertThat(next).isEqualTo(new Rejected(4));
	}

	// L-5
	@Test
	@DisplayName("Dado dois bloqueios já cumpridos, quando acerta e volta a errar 5 vezes, então o bloqueio recomeça em 5 minutos")
	void rightAttemptResetsTheLockDuration() {
		// Arrange
		failUntilBlocked();
		clock.advance(Duration.ofMinutes(5));
		failUntilBlocked();
		clock.advance(Duration.ofMinutes(10));
		right();

		// Act
		SetupCodeCheck result = failUntilBlocked();

		// Assert
		assertThat(result).isEqualTo(new Blocked(Duration.ofMinutes(5)));
	}

	// L-6. The check takes a moment on purpose: without synchronized, the other threads would pass the
	// "am I blocked?" question while the first ones are still checking
	@Test
	@DisplayName("Dado 50 requisições simultâneas erradas, quando todas tentam, então só 5 chegam a conferir o código")
	void concurrentAttemptsNeverGetMoreThanFiveChecks() throws Exception {
		// Arrange
		int threads = 50;
		AtomicInteger checks = new AtomicInteger();
		CountDownLatch ready = new CountDownLatch(threads);
		CountDownLatch start = new CountDownLatch(1);
		List<SetupCodeCheck> results = new ArrayList<>();

		// Act
		try (ExecutorService executor = Executors.newFixedThreadPool(threads)) {
			List<Future<SetupCodeCheck>> futures = new ArrayList<>();
			for (int i = 0; i < threads; i++) {
				futures.add(executor.submit(() -> {
					ready.countDown();
					start.await();
					return limiter.attempt(() -> {
						checks.incrementAndGet();
						pause(Duration.ofMillis(20));
						return false;
					});
				}));
			}
			assertThat(ready.await(10, TimeUnit.SECONDS)).as("all threads waiting to start").isTrue();
			start.countDown();
			for (Future<SetupCodeCheck> future : futures) {
				results.add(future.get(10, TimeUnit.SECONDS));
			}
		}

		// Assert
		assertThat(checks).hasValue(5);
		assertThat(results).filteredOn(Rejected.class::isInstance).containsExactlyInAnyOrder(new Rejected(4),
				new Rejected(3), new Rejected(2), new Rejected(1));
		assertThat(results).filteredOn(Blocked.class::isInstance).hasSize(46);
	}

	// L-7
	@Test
	@DisplayName("Dado um bloqueio, quando o relógio volta um dia, então a espera não passa da duração do bloqueio e ele acaba depois dela")
	void clockGoingBackNeverMakesTheLockLonger() {
		// Arrange
		failUntilBlocked();
		clock.advance(Duration.ofDays(-1));

		// Act
		SetupCodeCheck right = right();
		clock.advance(Duration.ofMinutes(5));
		SetupCodeCheck afterTheLock = wrong();

		// Assert
		assertThat(right).isEqualTo(new Blocked(Duration.ofMinutes(5)));
		assertThat(afterTheLock).isEqualTo(new Rejected(4));
	}

	// L-7. Accepted limitation: moving the clock forward ends the lock early (it takes server access)
	@Test
	@DisplayName("Dado um bloqueio, quando o relógio avança um ano, então o bloqueio acaba sem tempo negativo nem erro")
	void clockGoingForwardJustEndsTheLock() {
		// Arrange
		failUntilBlocked();
		clock.advance(Duration.ofDays(365));

		// Act
		SetupCodeCheck result = wrong();

		// Assert
		assertThat(result).isEqualTo(new Rejected(4));
	}

	// L-7
	@Test
	@DisplayName("Dado erros sem bloqueio, quando o relógio volta e avança, então a contagem continua sem erro")
	void clockChangesWithoutALockDoNotAffectTheCount() {
		// Arrange
		wrongTimes(2);

		// Act
		clock.advance(Duration.ofDays(-365));
		assertThatCode(this::wrong).doesNotThrowAnyException();
		clock.advance(Duration.ofDays(730));
		SetupCodeCheck fourth = wrong();

		// Assert
		assertThat(fourth).isEqualTo(new Rejected(1));
	}

	private static void pause(Duration duration) {
		try {
			Thread.sleep(duration);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}
}
