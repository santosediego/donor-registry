package com.santosediego.donorregistry.config;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

import com.santosediego.donorregistry.services.exceptions.MultipartNotAcceptedException;
import com.santosediego.donorregistry.services.exceptions.RequestBodyTooLargeException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Limit of the size of the body of every request, whoever sends it (login and first use are public).
 * Two barriers: the declared Content-Length refuses without reading a byte; and the bytes actually
 * read are counted (a body in chunks has no Content-Length, and the declared one may lie). Nothing of
 * the body is kept or logged: only a counter.
 *
 * The uploads (the two routes in UPLOAD_ROUTES, exact method and path, whatever the Content-Type) keep
 * their own limits (application.properties). Anywhere else a multipart request is refused at the start:
 * Tomcat reads the parts straight from the connection, not through the stream counted here.
 *
 * It runs before Spring Security (and before the filter that reads PUT and DELETE forms), so the limit
 * is the same for a public route and for someone without a login. Not a bean on purpose: see
 * BodySizeLimitConfig.
 */
class BodySizeLimitFilter extends OncePerRequestFilter {

	private static final Set<String> UPLOAD_ROUTES = Set.of("POST /donors/import", "PUT /settings/logo");

	/** A route with a limit of its own, and the text of it shown in the 413. */
	record RouteLimit(long bytes, String text) {
	}

	private final long limit;
	// Routes (exact method and path) that have a limit of their own instead of the global one
	private final Map<String, RouteLimit> routeLimits;
	// Looked up at the moment of use, like SecurityConfig: it does not exist in a context without the web
	private final ObjectProvider<HandlerExceptionResolver> errors;

	BodySizeLimitFilter(long limit, ObjectProvider<HandlerExceptionResolver> errors) {
		this(limit, Map.of(), errors);
	}

	BodySizeLimitFilter(long limit, Map<String, RouteLimit> routeLimits, ObjectProvider<HandlerExceptionResolver> errors) {
		this.limit = limit;
		this.routeLimits = routeLimits;
		this.errors = errors;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		if (UPLOAD_ROUTES.contains(request.getMethod() + " " + request.getRequestURI())) {
			chain.doFilter(request, response);
			return;
		}
		String contentType = request.getContentType();
		if (contentType != null && contentType.toLowerCase(Locale.ROOT).startsWith("multipart/form-data")) {
			refuse(request, response, new MultipartNotAcceptedException());
			return;
		}
		// Multipart was refused above for every route that is not an upload, this one included.
		RouteLimit own = routeLimits.get(request.getMethod() + " " + request.getRequestURI());
		long routeLimit = own == null ? limit : own.bytes();
		String limitText = own == null ? RequestBodyTooLargeException.DEFAULT_LIMIT : own.text();
		if (request.getContentLengthLong() > routeLimit) {
			refuse(request, response, new RequestBodyTooLargeException(limitText));
			return;
		}
		try {
			chain.doFilter(new CountingRequest(request, routeLimit, limitText), response);
		} catch (ServletException | RuntimeException e) {
			// Read outside the MVC (for example by the filter of PUT and DELETE forms): no ControllerAdvice
			// here, so the answer is built in this place, as long as nothing was sent yet
			if (!response.isCommitted() && causedByTheLimit(e)) {
				refuse(request, response, new RequestBodyTooLargeException(limitText));
				return;
			}
			throw e;
		}
	}

	private static boolean causedByTheLimit(Throwable e) {
		for (Throwable cause = e; cause != null; cause = cause.getCause()) {
			if (cause instanceof RequestBodyTooLargeException) {
				return true;
			}
		}
		return false;
	}

	// The security headers are written by a filter that comes later: the two that matter are set here
	private void refuse(HttpServletRequest request, HttpServletResponse response, RuntimeException reason) {
		response.setHeader("X-Content-Type-Options", "nosniff");
		response.setHeader("Cache-Control", "no-cache, no-store, max-age=0, must-revalidate");
		errors.getObject().resolveException(request, response, null, reason);
	}

	private static final class CountingRequest extends HttpServletRequestWrapper {

		private final long limit;
		private final String limitText;
		private ServletInputStream stream;
		private BufferedReader reader;

		CountingRequest(HttpServletRequest request, long limit, String limitText) {
			super(request);
			this.limit = limit;
			this.limitText = limitText;
		}

		@Override
		public ServletInputStream getInputStream() throws IOException {
			if (stream == null) {
				stream = new CountingStream(super.getInputStream(), limit, limitText);
			}
			return stream;
		}

		@Override
		public BufferedReader getReader() throws IOException {
			if (reader == null) {
				String name = getCharacterEncoding();
				Charset charset = name == null ? StandardCharsets.ISO_8859_1 : Charset.forName(name);
				reader = new BufferedReader(new InputStreamReader(getInputStream(), charset));
			}
			return reader;
		}
	}

	private static final class CountingStream extends ServletInputStream {

		private final ServletInputStream in;
		private final long limit;
		private final String limitText;
		private long count;

		CountingStream(ServletInputStream in, long limit, String limitText) {
			this.in = in;
			this.limit = limit;
			this.limitText = limitText;
		}

		private void count(long bytes) {
			if (bytes > 0) {
				count += bytes;
				if (count > limit) {
					throw new RequestBodyTooLargeException(limitText);
				}
			}
		}

		@Override
		public int read() throws IOException {
			int value = in.read();
			if (value >= 0) {
				count(1);
			}
			return value;
		}

		@Override
		public int read(byte[] buffer, int offset, int length) throws IOException {
			int read = in.read(buffer, offset, length);
			count(read);
			return read;
		}

		@Override
		public long skip(long n) throws IOException {
			long skipped = in.skip(n);
			count(skipped);
			return skipped;
		}

		@Override
		public int available() throws IOException {
			return in.available();
		}

		@Override
		public void close() throws IOException {
			in.close();
		}

		@Override
		public boolean isFinished() {
			return in.isFinished();
		}

		@Override
		public boolean isReady() {
			return in.isReady();
		}

		@Override
		public void setReadListener(ReadListener listener) {
			in.setReadListener(listener);
		}
	}
}
