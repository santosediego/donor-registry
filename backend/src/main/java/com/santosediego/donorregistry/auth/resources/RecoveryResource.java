package com.santosediego.donorregistry.auth.resources;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.santosediego.donorregistry.auth.dto.RecoveryCodeDTO;
import com.santosediego.donorregistry.auth.dto.RecoveryRequest;
import com.santosediego.donorregistry.auth.services.RecoveryCode;
import com.santosediego.donorregistry.auth.services.RecoveryService;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Password reset with the recovery code. Public and outside CSRF, like the login: it is called
 * without a session, and what protects it is the code in the body. It does not log in: the sessions
 * opened with the old password end at their next request (their password stamp no longer matches).
 */
@RestController
@RequestMapping("/auth")
public class RecoveryResource {

	private final RecoveryService service;

	public RecoveryResource(RecoveryService service) {
		this.service = service;
	}

	@PostMapping("/recovery")
	public ResponseEntity<RecoveryCodeDTO> reset(@RequestBody RecoveryRequest body, HttpServletRequest request) {
		RecoveryCode next = service.reset(request.getRemoteAddr(), body.getRecoveryCode(), body.getNewPassword());
		// The only time the new code is shown; the response is no-store, like every API response
		return ResponseEntity.ok(new RecoveryCodeDTO(next.formatted()));
	}
}
