package com.santosediego.donorregistry.auth.services;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/**
 * The life of a logged in session, kept in the server memory: starts at login, ends at logout,
 * after 30 minutes without requests or 8 hours after the login. The session holds the Spring
 * Security context, whose only data about the user is the account id.
 */
public class LoginSessions {

	public static final Duration IDLE_TIMEOUT = Duration.ofMinutes(30);
	public static final Duration ABSOLUTE_TIMEOUT = Duration.ofHours(8);

	private static final String LOGGED_IN_AT = LoginSessions.class.getName() + ".loggedInAt";
	private static final String LAST_SEEN_AT = LoginSessions.class.getName() + ".lastSeenAt";

	private static final Logger LOG = LoggerFactory.getLogger(LoginSessions.class);

	private final Clock clock;
	private final SecurityContextRepository contexts;

	public LoginSessions(Clock clock, SecurityContextRepository contexts) {
		this.clock = clock;
		this.contexts = contexts;
	}

	/** Always a new session: an id that existed before the login is never the logged in one. */
	public void start(Long accountId, HttpServletRequest request, HttpServletResponse response) {
		end(request);

		SecurityContext context = SecurityContextHolder.createEmptyContext();
		context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(accountId, null, List.of()));
		SecurityContextHolder.setContext(context);

		Instant now = clock.instant();
		HttpSession session = request.getSession(true);
		session.setAttribute(LOGGED_IN_AT, now);
		session.setAttribute(LAST_SEEN_AT, now);
		contexts.saveContext(context, request, response);
		LOG.info("Login succeeded.");
	}

	/** Invalidates the session in the server, if there is one. */
	public void end(HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		if (session != null) {
			invalidate(session);
		}
		SecurityContextHolder.clearContext();
	}

	/** Called on every request: ends an expired session, otherwise restarts its idle time. */
	public void expireOrRenew(HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		if (session == null) {
			return;
		}
		try {
			if (session.getAttribute(LOGGED_IN_AT) instanceof Instant loggedInAt
					&& session.getAttribute(LAST_SEEN_AT) instanceof Instant lastSeenAt) {
				Instant now = clock.instant();
				if (!now.isBefore(loggedInAt.plus(ABSOLUTE_TIMEOUT))
						|| !now.isBefore(lastSeenAt.plus(IDLE_TIMEOUT))) {
					session.invalidate();
				} else {
					session.setAttribute(LAST_SEEN_AT, now);
				}
			}
		} catch (IllegalStateException e) {
			// Another request invalidated it in the meantime: nothing left to do
		}
	}

	private static void invalidate(HttpSession session) {
		try {
			session.invalidate();
		} catch (IllegalStateException e) {
			// Already invalidated by another request
		}
	}
}
