package com.santosediego.donorregistry.auth.resources;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.santosediego.donorregistry.auth.dto.AdminCreatedDTO;
import com.santosediego.donorregistry.auth.dto.SetupAdminRequest;
import com.santosediego.donorregistry.auth.dto.SetupCodeRequest;
import com.santosediego.donorregistry.auth.dto.SetupStatusDTO;
import com.santosediego.donorregistry.auth.services.FirstUseService;

/**
 * First use. Public by design: what protects the code and the administrator creation is the setup
 * code, checked in every request. Errors become the project's error format in ResourceExceptionHandler.
 */
@RestController
@RequestMapping("/setup")
public class SetupResource {

	private final FirstUseService service;

	public SetupResource(FirstUseService service) {
		this.service = service;
	}

	// The only first use route that still answers after the administrator exists
	@GetMapping("/status")
	public ResponseEntity<SetupStatusDTO> status() {
		return ResponseEntity.ok(new SetupStatusDTO(service.isSetupRequired()));
	}

	@PostMapping("/code/verify")
	public ResponseEntity<Void> verifyCode(@RequestBody SetupCodeRequest request) {
		service.verifyCode(request.getSetupCode());
		return ResponseEntity.noContent().build();
	}

	@PostMapping("/admin")
	public ResponseEntity<AdminCreatedDTO> createAdministrator(@RequestBody SetupAdminRequest request) {
		FirstUseService.CreatedAdministrator created = service.createAdministrator(request.getSetupCode(),
				request.getUsername(), request.getPassword());
		// The only time the recovery code is shown; the response is no-store, like every API response
		return ResponseEntity.status(201)
				.body(new AdminCreatedDTO(created.id(), created.recoveryCode().formatted()));
	}
}
