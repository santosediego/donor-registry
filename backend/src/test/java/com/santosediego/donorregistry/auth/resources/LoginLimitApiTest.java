package com.santosediego.donorregistry.auth.resources;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import com.santosediego.donorregistry.auth.services.SetupCode;
import com.santosediego.donorregistry.auth.services.SetupCodeCheck;
import com.santosediego.donorregistry.auth.services.SetupCodeVerifier;
import com.santosediego.donorregistry.support.LoginApiTestSupport;
import com.santosediego.donorregistry.support.TestSetupCodes;

@ExtendWith(OutputCaptureExtension.class)
class LoginLimitApiTest extends LoginApiTestSupport {

	@Autowired
	SetupCodeVerifier verifier;

	private void fail(String from, int times) throws Exception {
		for (int i = 0; i < times; i++) {
			login(from, USERNAME, password + "x");
		}
	}

	@Test
	@DisplayName("Dado 4 erros, quando erra a 5ª vez, então responde 429 com Retry-After de 60 e registra só endereço e duração")
	void fifthFailureBlocks(CapturedOutput output) throws Exception {
		// Arrange
		fail(address, 4);

		// Act
		var result = login(address, USERNAME, password + "x");

		// Assert
		result.andExpect(status().isTooManyRequests()).andExpect(header().string("Retry-After", "60"))
				.andExpect(jsonPath("$.message").value("Muitas tentativas incorretas. Tente de novo em 1 minuto."));
		assertThat(output).contains("Login blocked for address " + address + " for 1 minutes.")
				.doesNotContain(USERNAME, password);
	}

	@Test
	@DisplayName("Dado um endereço bloqueado, quando o tempo passa, então a senha certa volta a entrar")
	void blockEnds() throws Exception {
		// Arrange
		fail(address, 5);
		CLOCK.advance(Duration.ofSeconds(59));
		int justBefore = loginStatus(address, USERNAME, password);
		CLOCK.advance(Duration.ofSeconds(1));

		// Act
		int after = loginStatus(address, USERNAME, password);

		// Assert
		assertThat(justBefore).isEqualTo(429);
		assertThat(after).isEqualTo(204);
	}

	@Test
	@DisplayName("Dado um endereço atacando, quando o administrador entra de outro endereço, então consegue")
	void administratorEntersFromAnotherAddress() throws Exception {
		// Arrange
		fail(address, 20);

		// Act
		int status = loginStatus(newAddress(), USERNAME, password);

		// Assert
		assertThat(status).isEqualTo(204);
	}

	@Test
	@DisplayName("Dado 50 erros simultâneos do mesmo endereço, quando chegam juntos, então 4 recebem 401 e 46 recebem 429")
	void simultaneousFailuresAreCountedOneByOne() throws Exception {
		// Arrange
		List<Callable<Integer>> tasks = new ArrayList<>();
		for (int i = 0; i < 50; i++) {
			tasks.add(() -> loginStatus(address, USERNAME, password + "x"));
		}
		List<Integer> statuses = new ArrayList<>();

		// Act
		try (var executor = Executors.newFixedThreadPool(50)) {
			for (var future : executor.invokeAll(tasks)) {
				statuses.add(future.get());
			}
		}

		// Assert
		assertThat(statuses).filteredOn(s -> s == 401).hasSize(4);
		assertThat(statuses).filteredOn(s -> s == 429).hasSize(46);
	}

	@Test
	@DisplayName("Dado um bloqueio, quando há tentativas durante ele, então não o estendem nem contam")
	void attemptsDuringTheBlockDoNotCount() throws Exception {
		// Arrange
		fail(address, 5);
		CLOCK.advance(Duration.ofSeconds(30));
		fail(address, 10);
		CLOCK.advance(Duration.ofSeconds(30));

		// Act
		var result = login(address, USERNAME, password + "x");

		// Assert
		result.andExpect(status().isUnauthorized());
	}

	@Test
	@DisplayName("Dado 4 erros e um login certo, quando erra de novo 4 vezes, então não é bloqueado")
	void successForgetsTheFailures() throws Exception {
		// Arrange
		fail(address, 4);
		login(address, USERNAME, password).andExpect(status().isNoContent());
		fail(address, 3);

		// Act
		int status = loginStatus(address, USERNAME, password + "x");

		// Assert
		assertThat(status).isEqualTo(401);
	}

	@Test
	@DisplayName("Dado corpos ilegíveis repetidos, quando depois erra a senha, então eles não contaram")
	void unreadableBodiesDoNotCount() throws Exception {
		// Arrange
		for (int i = 0; i < 10; i++) {
			postLogin(address, "{", null);
		}

		// Act
		int status = loginStatus(address, USERNAME, password + "x");

		// Assert
		assertThat(status).isEqualTo(401);
	}

	@Test
	@DisplayName("Dado dois endereços IPv6 do mesmo /64, quando os erros se somam, então dividem o limite")
	void sameIpv6PrefixSharesTheLimit() throws Exception {
		// Arrange
		fail("2001:db8:1:2::1", 3);
		fail("2001:db8:1:2:ffff::9", 1);

		// Act
		int samePrefix = loginStatus("2001:db8:1:2:abcd::7", USERNAME, password + "x");
		int otherPrefix = loginStatus("2001:db8:1:3::1", USERNAME, password + "x");

		// Assert
		assertThat(samePrefix).isEqualTo(429);
		assertThat(otherPrefix).isEqualTo(401);
	}

	@Test
	@DisplayName("Dado o limite do login esgotado e erros no primeiro uso, quando confere cada um, então um não conta no outro")
	void loginAndFirstUseCountersAreIndependent() throws Exception {
		// Arrange
		String code = TestSetupCodes.next();
		verifier.use(SetupCode.parse(code).orElseThrow());
		String wrongCode = TestSetupCodes.differingAt(code, 7);
		for (int i = 0; i < 4; i++) {
			verifier.check(wrongCode);
		}

		// Act
		int loginAfterSetupFailures = loginStatus(address, USERNAME, password + "x");
		fail(address, 4);
		SetupCodeCheck setupAfterLoginBlock = verifier.check(code);

		// Assert
		assertThat(loginAfterSetupFailures).isEqualTo(401);
		assertThat(setupAfterLoginBlock).isInstanceOf(SetupCodeCheck.Accepted.class);
		verifier.forget();
	}
}
