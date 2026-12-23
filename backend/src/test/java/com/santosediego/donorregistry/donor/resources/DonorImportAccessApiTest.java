package com.santosediego.donorregistry.donor.resources;

import static com.santosediego.donorregistry.support.ImportFiles.file;
import static com.santosediego.donorregistry.support.ImportFiles.utf8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;

import com.santosediego.donorregistry.support.LoginApiTestSupport;

import jakarta.servlet.http.Cookie;

/** Who may import: the CSRF token is sent by hand (cookie and header), like the front does. */
class DonorImportAccessApiTest extends LoginApiTestSupport {

	private static final String TOKEN = "token-de-teste";

	private int status(MockHttpSession session, boolean withToken) throws Exception {
		// Header only: nothing is written even when accepted
		MockMultipartHttpServletRequestBuilder request = multipart("/donors/import")
				.file(new MockMultipartFile("file", utf8(file())));
		if (session != null) {
			request.session(session);
		}
		if (withToken) {
			request.cookie(new Cookie("XSRF-TOKEN", TOKEN)).header("X-XSRF-TOKEN", TOKEN);
		}
		return mockMvc.perform(request).andReturn().getResponse().getStatus();
	}

	@Test
	@DisplayName("I-1: Dado sem login dá 401; logado sem o token CSRF dá 403; logado com o token dá 200")
	void needsLoginAndTheCsrfToken() throws Exception {
		// Arrange
		MockHttpSession session = loggedInSession();

		// Act
		int anonymous = status(null, true);
		int withoutToken = status(session, false);
		int allowed = status(session, true);

		// Assert
		assertThat(anonymous).isEqualTo(401);
		assertThat(withoutToken).isEqualTo(403);
		assertThat(allowed).isEqualTo(200);
	}
}
