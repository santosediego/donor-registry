package com.santosediego.donorregistry.auth.resources;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/**
 * P-7: lists every route the application registers (Spring MVC mappings) and checks that each one
 * is in the public list agreed in docs/PLANO.md or answers 401 without a login. A route added and
 * forgotten in the security rules cannot go unnoticed: this test fails.
 * It does not see what is outside Spring MVC (the H2 console servlet, static files).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RouteInventoryTest {

	/** The agreed list. Changing it is a decision, so it is written here by hand. */
	private static final Set<String> PUBLIC = Set.of("/setup/status", "/setup/code/verify", "/setup/admin",
			"/auth/login", "/auth/logout", "/auth/recovery", "/setup/restore");

	private static final Set<RequestMethod> CHANGING = Set.of(RequestMethod.POST, RequestMethod.PUT,
			RequestMethod.PATCH, RequestMethod.DELETE);

	@Autowired
	private MockMvc mockMvc;
	@Autowired
	private RequestMappingHandlerMapping mappings;

	private record Route(RequestMethod method, String path) {
		@Override
		public String toString() {
			return method + " " + path;
		}
	}

	private List<Route> registeredRoutes() {
		List<Route> routes = new ArrayList<>();
		for (RequestMappingInfo info : mappings.getHandlerMethods().keySet()) {
			Set<RequestMethod> methods = info.getMethodsCondition().getMethods();
			for (String pattern : info.getPathPatternsCondition().getPatternValues()) {
				for (RequestMethod method : methods.isEmpty() ? Set.of(RequestMethod.GET) : methods) {
					routes.add(new Route(method, pattern.replaceAll("\\{[^/]+}", "1")));
				}
			}
		}
		return routes;
	}

	@Test
	@DisplayName("P-7: Dado todas as rotas registradas, quando chamadas sem login, então só as públicas combinadas respondem diferente de 401")
	void everyRouteIsPublicOnPurposeOrProtected() throws Exception {
		// Arrange
		List<Route> routes = registeredRoutes();
		Set<String> notProtected = new TreeSet<>();

		// Act
		for (Route route : routes) {
			int status = mockMvc.perform(request(HttpMethod.valueOf(route.method().name()), route.path()).with(csrf().asHeader()))
					.andReturn().getResponse().getStatus();
			if (status != 401) {
				notProtected.add(route.path());
			}
		}

		// Assert
		assertThat(routes).as("routes found (a test that finds nothing proves nothing)").hasSizeGreaterThan(8);
		assertThat(notProtected).isEqualTo(PUBLIC);
	}

	@Test
	@DisplayName("C-1: Dado toda rota protegida que altera dados, quando chamada sem token, então responde 403")
	void everyProtectedChangingRouteNeedsTheToken() throws Exception {
		// Arrange
		List<Route> changing = registeredRoutes().stream()
				.filter(route -> CHANGING.contains(route.method()) && !PUBLIC.contains(route.path())).toList();
		List<String> withoutCsrf = new ArrayList<>();

		// Act
		for (Route route : changing) {
			int status = mockMvc.perform(request(HttpMethod.valueOf(route.method().name()), route.path()))
					.andReturn().getResponse().getStatus();
			if (status != 403) {
				withoutCsrf.add(route + " -> " + status);
			}
		}

		// Assert
		assertThat(changing).as("changing routes found").hasSizeGreaterThanOrEqualTo(3);
		assertThat(withoutCsrf).isEmpty();
	}
}
