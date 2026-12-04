package com.santosediego.donorregistry.auth.resources;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import com.santosediego.donorregistry.support.LoginApiTestSupport;

/** The session as the server keeps it. The cookie itself is checked with a real server. */
class LogoutAndSessionApiTest extends LoginApiTestSupport {

	// Any existing route: what matters is that a request goes through the expiry filter
	private static final String ANY_ROUTE = "/setup/status";

	private MockHttpServletResponse logout(MockHttpSession session) throws Exception {
		var builder = MockMvcRequestBuilders.post("/auth/logout");
		if (session != null) {
			builder.session(session);
		}
		return mockMvc.perform(builder).andReturn().getResponse();
	}

	@Test
	@DisplayName("Dado um usuário logado, quando faz logout, então a sessão é invalidada no servidor")
	void logoutInvalidatesTheSession() throws Exception {
		// Arrange
		MockHttpSession session = loggedInSession();

		// Act
		MockHttpServletResponse response = logout(session);

		// Assert
		assertThat(response.getStatus()).isEqualTo(204);
		assertThat(session.isInvalid()).isTrue();
	}

	@Test
	@DisplayName("Dado logout sem sessão ou repetido, quando chamado, então a resposta é sempre a mesma")
	void logoutAlwaysAnswersTheSame() throws Exception {
		// Arrange
		MockHttpSession session = loggedInSession();
		MockHttpServletResponse withSession = logout(session);

		// Act
		MockHttpServletResponse withoutSession = logout(null);
		MockHttpServletResponse again = logout(new MockHttpSession());

		// Assert
		for (MockHttpServletResponse response : List.of(withoutSession, again)) {
			assertThat(response.getStatus()).isEqualTo(withSession.getStatus());
			assertThat(response.getHeader("Set-Cookie")).isEqualTo(withSession.getHeader("Set-Cookie"))
					.startsWith("donor_registry_session=;").contains("Max-Age=0");
			assertThat(response.getContentAsString()).isEmpty();
		}
	}

	@Test
	@DisplayName("Dado uma sessão parada por 30 minutos, quando chega um pedido, então ela é encerrada")
	void idleSessionExpires() throws Exception {
		// Arrange
		MockHttpSession session = loggedInSession();
		CLOCK.advance(Duration.ofMinutes(30));

		// Act
		var result = get(ANY_ROUTE, session);

		// Assert
		result.andExpect(status().isOk());
		assertThat(session.isInvalid()).isTrue();
	}

	@Test
	@DisplayName("Dado pedidos a cada 29 minutos, quando passam mais de 30 no total, então a sessão continua")
	void requestsRestartTheIdleTime() throws Exception {
		// Arrange
		MockHttpSession session = loggedInSession();
		CLOCK.advance(Duration.ofMinutes(29));
		get(ANY_ROUTE, session);
		CLOCK.advance(Duration.ofMinutes(29));

		// Act
		get(ANY_ROUTE, session);

		// Assert
		assertThat(session.isInvalid()).isFalse();
	}

	@Test
	@DisplayName("Dado uma sessão sempre em uso, quando completa 8 horas, então ela é encerrada")
	void sessionHasAnAbsoluteLimit() throws Exception {
		// Arrange
		MockHttpSession session = loggedInSession();
		for (int i = 0; i < 23; i++) { // 7h40
			CLOCK.advance(Duration.ofMinutes(20));
			get(ANY_ROUTE, session);
		}
		boolean aliveBefore = !session.isInvalid();
		CLOCK.advance(Duration.ofMinutes(20));

		// Act
		get(ANY_ROUTE, session);

		// Assert
		assertThat(aliveBefore).isTrue();
		assertThat(session.isInvalid()).isTrue();
	}

	@Test
	@DisplayName("Dado dois logins certos simultâneos, quando terminam, então há duas sessões")
	void simultaneousLoginsCreateTwoSessions() throws Exception {
		// Arrange
		Callable<MvcResult> task = () -> login(address, USERNAME, password).andReturn();
		List<MockHttpSession> sessions = new ArrayList<>();

		// Act
		try (var executor = Executors.newFixedThreadPool(2)) {
			for (var future : executor.invokeAll(List.of(task, task))) {
				sessions.add((MockHttpSession) future.get().getRequest().getSession(false));
			}
		}

		// Assert
		assertThat(sessions).extracting(MockHttpSession::getId).doesNotHaveDuplicates().hasSize(2);
		assertThat(sessions).noneMatch(MockHttpSession::isInvalid);
	}
}
