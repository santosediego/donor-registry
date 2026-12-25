package com.santosediego.donorregistry.auth.resources;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import com.jayway.jsonpath.JsonPath;
import com.santosediego.donorregistry.auth.entities.UserAccount;
import com.santosediego.donorregistry.auth.services.PasswordHasher;
import com.santosediego.donorregistry.auth.services.RecoveryCodeGenerator;
import com.santosediego.donorregistry.support.LoginApiTestSupport;
import com.santosediego.donorregistry.support.TestPasswords;

import tools.jackson.databind.json.JsonMapper;

/**
 * R-5: the same recovery code used by several requests at once has one winner. The requests come
 * from different addresses, so the limiter (one lock per address) does not put them in a row: what
 * decides is the conditional update in the database.
 */
// Many hashes at once on purpose: a long wait, so a slow machine answers no 503 here
@TestPropertySource(properties = "app.password-hash.max-wait=60s")
class RecoveryConcurrencyTest extends LoginApiTestSupport {

	private static final int REQUESTS = 8;

	@Autowired
	private JsonMapper jsonMapper;
	@Autowired
	private PasswordHasher hasher;
	@Autowired
	private RecoveryCodeGenerator generator;

	private String giveTheAdministratorACode() {
		String code = generator.next().formatted();
		UserAccount account = accounts.findById(adminId).orElseThrow();
		account.setRecoveryCodeHash(hasher.hash(code.replace("-", "")));
		accounts.saveAndFlush(account);
		return code;
	}

	private MockHttpServletResponse recover(String remoteAddress, String code, String newPassword) throws Exception {
		Map<String, Object> body = new HashMap<>();
		body.put("recoveryCode", code);
		body.put("newPassword", newPassword);
		return mockMvc.perform(from(MockMvcRequestBuilders.post("/auth/recovery")
				.contentType(MediaType.APPLICATION_JSON).content(jsonMapper.writeValueAsString(body)), remoteAddress))
				.andReturn().getResponse();
	}

	@Test
	@DisplayName("R-5: Dado 8 pedidos simultâneos com o mesmo código certo, quando chegam juntos, então só um recebe 200, os outros 403, e ficam a senha e o código novo do vencedor")
	void onlyOneRequestWinsTheCode() throws Exception {
		// Arrange
		String code = giveTheAdministratorACode();
		List<String> passwords = new ArrayList<>();
		List<Callable<MockHttpServletResponse>> tasks = new ArrayList<>();
		for (int i = 0; i < REQUESTS; i++) {
			String newPassword = TestPasswords.next();
			String remoteAddress = newAddress();
			passwords.add(newPassword);
			tasks.add(() -> recover(remoteAddress, code, newPassword));
		}

		// Act
		List<MockHttpServletResponse> responses = runTogether(tasks);

		// Assert
		List<Integer> statuses = responses.stream().map(MockHttpServletResponse::getStatus).toList();
		assertThat(statuses).filteredOn(s -> s == 200).hasSize(1);
		assertThat(statuses).filteredOn(s -> s == 403).hasSize(REQUESTS - 1);
		int winner = statuses.indexOf(200);
		String winnerCode = JsonPath.read(responses.get(winner).getContentAsString(), "$.recoveryCode");
		UserAccount account = accounts.findById(adminId).orElseThrow();
		assertThat(hasher.matches(winnerCode.replace("-", ""), account.getRecoveryCodeHash())).isTrue();
		assertThat(hasher.matches(passwords.get(winner), account.getPasswordHash())).isTrue();
	}

	@Test
	@DisplayName("R-5: Dado o hash de um código que já foi trocado, quando grava pela atualização condicional, então nenhuma linha muda")
	void theConditionalUpdateRefusesAStaleCode() {
		// Arrange
		giveTheAdministratorACode();
		UserAccount before = accounts.findById(adminId).orElseThrow();
		String staleCodeHash = hasher.hash("0000000000000000");

		// Act
		int changed = accounts.replacePasswordAndRecoveryCode(adminId, staleCodeHash, "novo-hash-da-senha",
				"novo-hash-do-codigo", Instant.now());

		// Assert
		assertThat(changed).isZero();
		UserAccount after = accounts.findById(adminId).orElseThrow();
		assertThat(after.getPasswordHash()).isEqualTo(before.getPasswordHash());
		assertThat(after.getRecoveryCodeHash()).isEqualTo(before.getRecoveryCodeHash());
	}

	/** Every task waits at the starting line; the latch releases them at once. Fails if one of them throws. */
	private static <T> List<T> runTogether(List<Callable<T>> tasks) throws Exception {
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
