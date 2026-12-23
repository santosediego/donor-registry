package com.santosediego.donorregistry.auth.config;

import java.io.IOException;

import org.springframework.http.HttpMethod;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Spring Security creates the CSRF token only when someone reads it, and the XSRF-TOKEN cookie
 * is written at that moment. Reading it on every GET means the very first response (for
 * example GET /setup/status) already brings the cookie the front needs. Not a bean on purpose.
 */
class CsrfCookieFilter extends OncePerRequestFilter {

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		// Only on GET: responses to login, logout and first use keep exactly the cookies they had
		if (HttpMethod.GET.matches(request.getMethod())
				&& request.getAttribute(CsrfToken.class.getName()) instanceof CsrfToken token) {
			token.getToken();
		}
		chain.doFilter(request, response);
	}
}
