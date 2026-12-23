package com.santosediego.donorregistry.auth.resources;

import org.springframework.beans.factory.ObjectProvider;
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
import com.santosediego.donorregistry.auth.services.RestoreAvailability;

/**
 * First use. Public by design: what protects the code and the administrator creation is the setup
 * code, checked in every request. Errors become the project's error format in ResourceExceptionHandler.
 */
@RestController
@RequestMapping("/setup")
public class SetupResource {

	private final FirstUseService service;
	private final ObjectProvider<RestoreAvailability> restoreAvailability;

	public SetupResource(FirstUseService service, ObjectProvider<RestoreAvailability> restoreAvailability) {
		this.service = service;
		this.restoreAvailability = restoreAvailability;
	}

	// The only first use route that still answers after the administrator exists
	@GetMapping("/status")
	public ResponseEntity<SetupStatusDTO> status() {
		return ResponseEntity.ok(new SetupStatusDTO(service.isSetupRequired(),
				restoreAvailability.stream().anyMatch(RestoreAvailability::canRestore)));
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
