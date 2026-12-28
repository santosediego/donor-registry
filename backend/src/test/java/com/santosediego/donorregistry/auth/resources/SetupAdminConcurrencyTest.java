package com.santosediego.donorregistry.auth.resources;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.UnsupportedEncodingException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import com.jayway.jsonpath.JsonPath;
import com.santosediego.donorregistry.auth.repositories.UserAccountRepository;
import com.santosediego.donorregistry.auth.services.SetupCodeCheck;
import com.santosediego.donorregistry.auth.services.SetupCodeFile;
import com.santosediego.donorregistry.auth.services.SetupCodeVerifier;
import com.santosediego.donorregistry.support.FirstUseApiTestSupport;
import com.santosediego.donorregistry.support.TestPasswords;

import tools.jackson.databind.json.JsonMapper;

/**
 * The first use under real concurrency: many requests at the same moment, each in its own thread,
 * released together by a latch. The database (H2 here; PostgreSQL when the datasource is replaced
 * by the environment) decides who wins.
 */
// Many hashes at once on purpose: a long wait, so a slow machine answers no 503 here
@TestPropertySource(properties = "app.password-hash.max-wait=60s")
class SetupAdminConcurrencyTest extends FirstUseApiTestSupport {

	@Autowired
	SetupAdminConcurrencyTest(MockMvc mockMvc, SetupCodeVerifier verifier, UserAccountRepository accounts,
			SetupCodeFile codeFile, JsonMapper jsonMapper) {
		super(mockMvc, verifier, accounts, codeFile, jsonMapper);
	}

	@ParameterizedTest(name = "{0} pedidos ao mesmo tempo")
	@ValueSource(ints = { 2, 20 })
	@DisplayName("Dado vários pedidos simultâneos de criar o administrador com o código certo, quando todos chegam juntos, então só um recebe 201, os outros 404, e há uma só linha")
	void onlyOneAdministratorIsCreated(int requests) throws Exception {
		// Arrange
		List<Callable<MockHttpServletResponse>> tasks = new ArrayList<>();
		for (int i = 0; i < requests; i++) {
			String username = "admin.corrida." + i;
			String password = TestPasswords.next();
			tasks.add(() -> createAdmin(code, username, password).andReturn().getResponse());
		}

		// Act
		List<MockHttpServletResponse> responses = runTogether(tasks);

		// Assert
		List<Integer> statuses = responses.stream().map(MockHttpServletResponse::getStatus).toList();
		assertThat(statuses).filteredOn(s -> s == 201).hasSize(1);
		assertThat(statuses).filteredOn(s -> s == 404).hasSize(requests - 1);
		assertThat(accounts.count()).isEqualTo(1);
		assertThat(verifier.check(code)).isEqualTo(new SetupCodeCheck.Unavailable());
	}

	@Test
	@DisplayName("Dado 50 pedidos simultâneos com código errado, quando todos chegam juntos, então só 4 recebem 403 (com 4, 3, 2 e 1 tentativas) e os outros 46 recebem 429")
	void fiftyWrongCodesAreCountedByOneAtomicCounter() throws Exception {
		// Arrange
		List<Callable<MockHttpServletResponse>> tasks = new ArrayList<>();
		for (int i = 0; i < 50; i++) {
			String wrong = wrongCode();
			boolean useVerify = i % 2 == 0; // both endpoints at once: the counter is shared
			tasks.add(() -> (useVerify ? verify(wrong) : createAdmin(wrong, "admin.teste", TestPasswords.next()))
					.andReturn().getResponse());
		}

		// Act
		List<MockHttpServletResponse> responses = runTogether(tasks);

		// Assert
		List<MockHttpServletResponse> rejected = responses.stream().filter(r -> r.getStatus() == 403).toList();
		assertThat(rejected).hasSize(4);
		assertThat(rejected.stream().map(r -> JsonPath.<Integer>read(bodyOf(r), "$.attemptsLeft")).toList())
				.containsExactlyInAnyOrder(4, 3, 2, 1);
		assertThat(responses.stream().filter(r -> r.getStatus() == 429)).hasSize(46);
		assertThat(accounts.count()).isZero();
	}

	private static String bodyOf(MockHttpServletResponse response) {
		try {
			return response.getContentAsString();
		} catch (UnsupportedEncodingException e) {
			throw new IllegalStateException(e);
		}
	}

	/** Every task waits at the starting line; the latch releases them at once. Fails if one of them throws. */
	private <T> List<T> runTogether(List<Callable<T>> tasks) throws Exception {
		ExecutorService pool = Executors.newFixedThreadPool(tasks.size());
		try {
			CountDownLatch ready = new CountDownLatch(tasks.size());
			CountDownLatch start = new CountDownLatch(1);
			List<Future<T>> futures = new ArrayList<>();
			for (Callable<T> task : tasks) {
				futures.add(pool.submit(() -> {
					ready.countDown();
					start.await();
					return task.call();
				}));
			}
			assertThat(ready.await(30, TimeUnit.SECONDS)).as("all threads ready").isTrue();
			start.countDown();
			List<T> results = new ArrayList<>();
			for (Future<T> future : futures) {
				results.add(future.get(60, TimeUnit.SECONDS));
			}
			return results;
		} finally {
			pool.shutdownNow();
		}
	}
}
