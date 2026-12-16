package com.santosediego.donorregistry.auth.config;

import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Reads the CSRF token only from the header (X-XSRF-TOKEN), never from a "_csrf" parameter. The default
 * handler falls back to the parameter when the header is missing, and asking for a parameter makes the
 * server read the form or the multipart body (up to 6 MB) before it knows whether there is a login.
 */
class HeaderOnlyCsrfTokenRequestHandler extends CsrfTokenRequestAttributeHandler {

	@Override
	public String resolveCsrfTokenValue(HttpServletRequest request, CsrfToken csrfToken) {
		return request.getHeader(csrfToken.getHeaderName());
	}
}
