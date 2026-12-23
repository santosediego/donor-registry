package com.santosediego.donorregistry.auth.config;

import java.io.IOException;

import org.springframework.web.filter.OncePerRequestFilter;

import com.santosediego.donorregistry.auth.services.LoginSessions;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Runs before Spring Security reads the session, so an expired session is gone before anyone can
 * use it. Not a bean on purpose: a Filter bean would also be registered outside the security chain.
 */
class SessionExpiryFilter extends OncePerRequestFilter {

	private final LoginSessions sessions;

	SessionExpiryFilter(LoginSessions sessions) {
		this.sessions = sessions;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		sessions.expireOrRenew(request);
		chain.doFilter(request, response);
	}
}
