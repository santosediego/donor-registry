package com.santosediego.donorregistry.auth.resources;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.santosediego.donorregistry.auth.dto.LoginRequest;
import com.santosediego.donorregistry.auth.services.LoginService;
import com.santosediego.donorregistry.auth.services.LoginSessions;
import com.santosediego.donorregistry.auth.services.SessionPasswordStamps;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** Login and logout. Errors become the project's error format in ResourceExceptionHandler. */
@RestController
@RequestMapping("/auth")
public class AuthResource {

	private final LoginService service;
	private final LoginSessions sessions;
	private final SessionPasswordStamps stamps;
	private final String cookieName;
	private final boolean cookieSecure;

	public AuthResource(LoginService service, LoginSessions sessions, SessionPasswordStamps stamps,
			@Value("${server.servlet.session.cookie.name}") String cookieName,
			@Value("${server.servlet.session.cookie.secure}") boolean cookieSecure) {
		this.service = service;
		this.sessions = sessions;
		this.stamps = stamps;
		this.cookieName = cookieName;
		this.cookieSecure = cookieSecure;
	}

	@PostMapping("/login")
	public ResponseEntity<Void> login(@RequestBody LoginRequest body, HttpServletRequest request,
			HttpServletResponse response) {
		Long accountId = service.authenticate(request.getRemoteAddr(), body.getUsername(), body.getPassword());
		sessions.start(accountId, request, response);
		stamps.record(request, accountId);
		return ResponseEntity.noContent().build();
	}

	// Same answer with or without a session
	@PostMapping("/logout")
	public ResponseEntity<Void> logout(HttpServletRequest request) {
		sessions.end(request);
		ResponseCookie expired = ResponseCookie.from(cookieName, "")
				.path("/")
				.httpOnly(true)
				.secure(cookieSecure)
				.sameSite("Strict")
				.maxAge(Duration.ZERO)
				.build();
		return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, expired.toString()).build();
	}
}
