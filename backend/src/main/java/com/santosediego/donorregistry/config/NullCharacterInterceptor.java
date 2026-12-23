package com.santosediego.donorregistry.config;

import org.springframework.web.servlet.HandlerInterceptor;

import com.santosediego.donorregistry.services.exceptions.NullCharacterException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Refuses %00 in the query string (search and any parameter added later). It reads only the raw
 * query string: asking for a parameter would make the server read a form or multipart body. Every
 * "%" starts an escape, so "%2500" (the literal text "%00") does not contain "%00" and passes.
 * Runs after Spring Security, so a request without login is still answered 401.
 */
class NullCharacterInterceptor implements HandlerInterceptor {

	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
		String query = request.getQueryString();
		if (query != null && query.contains("%00")) {
			throw new NullCharacterException();
		}
		return true;
	}
}
