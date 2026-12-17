package com.santosediego.donorregistry.backup.resources;

import java.io.IOException;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import com.santosediego.donorregistry.backup.dto.BackupRestoreResult;
import com.santosediego.donorregistry.backup.services.BackupRestoreService;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Restoring a backup on a new installation. PUBLIC, like the rest of the first use: what protects it is
 * the setup code, in the X-Setup-Code header, checked BEFORE the body is read. The method takes the
 * request itself and no @RequestBody on purpose: Spring reads nothing, the service reads the body when it
 * decides to. The body is raw bytes (no multipart: Spring would read all of it before this method runs).
 */
@RestController
public class BackupRestoreResource {

	private final BackupRestoreService service;

	public BackupRestoreResource(BackupRestoreService service) {
		this.service = service;
	}

	@PostMapping(path = "/setup/restore", consumes = MediaType.APPLICATION_OCTET_STREAM_VALUE)
	public ResponseEntity<BackupRestoreResult> restore(HttpServletRequest request,
			@RequestHeader(name = "X-Setup-Code", required = false) String setupCode) throws IOException {
		return ResponseEntity.ok(service.restore(setupCode, request::getInputStream));
	}
}
