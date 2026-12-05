package com.santosediego.donorregistry.support;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Login tests against a real server (Tomcat): only it creates the session cookie and applies the
 * proxy settings. Adds a route that exists only in tests and tells who the cookie belongs to.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(LoginServerTestSupport.ProbeConfig.class)
public abstract class LoginServerTestSupport extends LoginApiTestSupport {

	@LocalServerPort
	private int port;

	private final HttpClient client = HttpClient.newHttpClient();

	@TestConfiguration(proxyBeanMethods = false)
	static class ProbeConfig {

		@Bean
		Probe probe() {
			return new Probe();
		}
	}

	// TestComponent: never picked up by component scanning, so no other test context has this route
	@TestComponent
	@RestController
	static class Probe {

		@GetMapping("/test-only/who")
		String who() {
			Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
			return authentication != null && authentication.getPrincipal() instanceof Long id ? "account " + id
					: "nobody";
		}
	}

	private HttpRequest.Builder request(String path) {
		return HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path));
	}

	private HttpResponse<String> send(HttpRequest.Builder builder) throws IOException, InterruptedException {
		return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
	}

	/** Headers come in name and value pairs. */
	protected HttpResponse<String> httpLogin(String rawPassword, String... headers) throws Exception {
		HttpRequest.Builder builder = request("/auth/login").header("Content-Type", "application/json")
				.POST(HttpRequest.BodyPublishers.ofString(loginBody(USERNAME, rawPassword)));
		if (headers.length > 0) {
			builder.headers(headers);
		}
		return send(builder);
	}

	protected void httpLogout(String cookie) throws Exception {
		send(request("/auth/logout").header("Cookie", cookie).POST(HttpRequest.BodyPublishers.noBody()));
	}

	protected String who(String cookie) throws Exception {
		return send(request("/test-only/who").header("Cookie", cookie)).body();
	}

	/** "name=value" of the Set-Cookie header, ready to be sent back. */
	protected static String cookieOf(HttpResponse<?> response) {
		return response.headers().firstValue("Set-Cookie").orElseThrow().split(";")[0];
	}
}
