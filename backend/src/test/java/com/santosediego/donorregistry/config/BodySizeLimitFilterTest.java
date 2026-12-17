package com.santosediego.donorregistry.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.servlet.HandlerExceptionResolver;

import com.santosediego.donorregistry.services.exceptions.RequestBodyTooLargeException;

/**
 * The count of bytes when the body is read as text (getReader()). Nothing in the application reads a body
 * this way today (Jackson uses getInputStream()), so only a direct test keeps this path from escaping the
 * limit if some component starts to use it. No server: the filter is called with a request in memory.
 */
class BodySizeLimitFilterTest {

	private static final int LIMIT = 64 * 1024;

	@ParameterizedTest(name = "{0} bytes lidos por getReader() -> recusado: {1}")
	@CsvSource({ "65536,false", "65537,true" })
	@DisplayName("C-2: Dado um corpo lido por getReader(), quando tem 64 KiB passa e com 1 byte a mais é recusado")
	void theBodyReadAsTextIsCountedToo(int size, boolean refused) throws Exception {
		// Arrange
		List<Throwable> answered = new ArrayList<>();
		HandlerExceptionResolver resolver = (request, response, handler, e) -> {
			answered.add(e);
			return null;
		};
		@SuppressWarnings("unchecked")
		ObjectProvider<HandlerExceptionResolver> errors = mock(ObjectProvider.class);
		when(errors.getObject()).thenReturn(resolver);
		BodySizeLimitFilter filter = new BodySizeLimitFilter(LIMIT, errors);
		// The mock declares the size of what it holds; a body in chunks declares none. Only the count is tested
		// here, so the first barrier (the declared Content-Length) must not be the one that answers
		MockHttpServletRequest request = new MockHttpServletRequest("POST", "/auth/login") {
			@Override
			public long getContentLengthLong() {
				return -1;
			}
		};
		request.setCharacterEncoding("UTF-8");
		request.setContent("a".repeat(size).getBytes(StandardCharsets.UTF_8));
		long[] charactersRead = { 0 };

		// Act
		filter.doFilter(request, new MockHttpServletResponse(), (req, res) -> {
			try (Reader reader = req.getReader()) {
				char[] buffer = new char[4096];
				int read;
				while ((read = reader.read(buffer)) != -1) {
					charactersRead[0] += read;
				}
			}
		});

		// Assert
		if (refused) {
			assertThat(answered).hasSize(1).first().isInstanceOf(RequestBodyTooLargeException.class);
		} else {
			assertThat(answered).isEmpty();
			assertThat(charactersRead[0]).isEqualTo(size);
		}
	}
}
