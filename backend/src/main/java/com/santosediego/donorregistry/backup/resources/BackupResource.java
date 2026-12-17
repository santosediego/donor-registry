package com.santosediego.donorregistry.backup.resources;

import java.time.LocalDate;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.santosediego.donorregistry.backup.dto.BackupExportRequest;
import com.santosediego.donorregistry.backup.services.BackupExportService;

/** Protected (login and CSRF token): the password goes in the body, never in the URL. */
@RestController
@RequestMapping("/backup")
public class BackupResource {

	private final BackupExportService service;

	public BackupResource(BackupExportService service) {
		this.service = service;
	}

	@PostMapping("/export")
	public ResponseEntity<byte[]> export(@RequestBody BackupExportRequest request) {
		byte[] file = service.export(request.password(), request.confirmation());
		// Only the date in the name: nothing about whose data it is. No-store comes from Spring Security
		return ResponseEntity.ok()
				.contentType(MediaType.APPLICATION_OCTET_STREAM)
				.contentLength(file.length)
				.header(HttpHeaders.CONTENT_DISPOSITION,
						ContentDisposition.attachment().filename("backup-" + LocalDate.now() + ".drbak").build().toString())
				.body(file);
	}
}
