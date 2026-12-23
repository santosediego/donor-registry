package com.santosediego.donorregistry.auth.config;

import java.io.IOException;

import org.springframework.web.filter.OncePerRequestFilter;

import com.santosediego.donorregistry.auth.services.SessionPasswordStamps;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Runs before Spring Security reads the session, so a session of an old password is gone before
 * anyone can use it. Not a bean on purpose: a Filter bean would also be registered outside the security chain.
 */
class PasswordStampFilter extends OncePerRequestFilter {

	private final SessionPasswordStamps stamps;

	PasswordStampFilter(SessionPasswordStamps stamps) {
		this.stamps = stamps;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		stamps.checkOrEnd(request);
		chain.doFilter(request, response);
	}
}
