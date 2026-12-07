package com.santosediego.donorregistry.auth.resources;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.santosediego.donorregistry.auth.dto.ChangePasswordRequest;
import com.santosediego.donorregistry.auth.services.PasswordChangeService;
import com.santosediego.donorregistry.auth.services.SessionPasswordStamps;
import com.santosediego.donorregistry.auth.services.exceptions.NotAuthenticatedException;

import jakarta.servlet.http.HttpServletRequest;

/** Password change of the logged in administrator. A protected route: it needs a login and the CSRF token. */
@RestController
@RequestMapping("/auth")
public class PasswordResource {

	private final PasswordChangeService service;
	private final SessionPasswordStamps stamps;

	public PasswordResource(PasswordChangeService service, SessionPasswordStamps stamps) {
		this.service = service;
		this.stamps = stamps;
	}

	@PostMapping("/password")
	public ResponseEntity<Void> change(@RequestBody ChangePasswordRequest body, Authentication authentication,
			HttpServletRequest request) {
		Long accountId = accountId(authentication);
		service.change(accountId, body.getCurrentPassword(), body.getNewPassword());
		// The other sessions end at their next request (their stamp no longer matches); this one goes on
		stamps.renew(request, accountId);
		return ResponseEntity.noContent().build();
	}

	// The login stores only the account id as the principal (see LoginSessions.start)
	private static Long accountId(Authentication authentication) {
		if (authentication != null && authentication.getPrincipal() instanceof Long id) {
			return id;
		}
		throw new NotAuthenticatedException();
	}
}
