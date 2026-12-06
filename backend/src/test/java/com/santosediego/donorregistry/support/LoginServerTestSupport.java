package com.santosediego.donorregistry.support;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

/**
 * Login tests against a real server (Tomcat): only it creates the session cookie and applies the
 * proxy settings. A real protected route tells whether the cookie still works.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public abstract class LoginServerTestSupport extends LoginApiTestSupport {

	@LocalServerPort
	private int port;

	private final HttpClient client = HttpClient.newHttpClient();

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

	/** The headers of a GET without login (first use status is public). */
	protected HttpResponse<String> httpGetPublic(String path) throws Exception {
		return send(request(path));
	}

	/** GET with the cookie of a login ("name=value"), or without any cookie when it is null. */
	protected HttpResponse<String> httpGet(String path, String cookie) throws Exception {
		HttpRequest.Builder builder = request(path);
		if (cookie != null) {
			builder.header("Cookie", cookie);
		}
		return send(builder);
	}

	protected void httpLogout(String cookie) throws Exception {
		send(request("/auth/logout").header("Cookie", cookie).POST(HttpRequest.BodyPublishers.noBody()));
	}

	/** Status of a real protected route: 200 while the cookie is a logged in session, 401 otherwise. */
	protected int protectedRouteStatus(String cookie) throws Exception {
		return send(request("/donors?size=1").header("Cookie", cookie)).statusCode();
	}

	/** "name=value" of the Set-Cookie header, ready to be sent back. */
	protected static String cookieOf(HttpResponse<?> response) {
		return response.headers().firstValue("Set-Cookie").orElseThrow().split(";")[0];
	}
}
