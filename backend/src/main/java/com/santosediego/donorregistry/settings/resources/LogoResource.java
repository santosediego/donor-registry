package com.santosediego.donorregistry.settings.resources;

import java.io.IOException;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.santosediego.donorregistry.settings.dto.LogoDTO;
import com.santosediego.donorregistry.settings.dto.SettingsDTO;
import com.santosediego.donorregistry.settings.services.LogoService;
import com.santosediego.donorregistry.settings.services.SettingsService;

/** All routes need a login: they are not in the public list of SecurityConfig. */
@RestController
@RequestMapping(value = "/settings/logo")
public class LogoResource {

	private final LogoService service;
	private final SettingsService settingsService;

	public LogoResource(LogoService service, SettingsService settingsService) {
		this.service = service;
		this.settingsService = settingsService;
	}

	// The content type is the one detected when the logo was saved, never what a client declared.
	// The security headers (nosniff, Content-Security-Policy) come from SecurityConfig.
	@GetMapping
	public ResponseEntity<byte[]> find() {
		LogoDTO logo = service.find();
		return ResponseEntity.ok().contentType(MediaType.parseMediaType(logo.contentType())).body(logo.content());
	}

	// Only the bytes are taken from the upload: its name and declared type are ignored
	@PutMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ResponseEntity<SettingsDTO> replace(@RequestPart("file") MultipartFile file) throws IOException {
		service.replace(file.getBytes());
		return ResponseEntity.ok().body(settingsService.find());
	}

	@DeleteMapping
	public ResponseEntity<Void> remove() {
		service.remove();
		return ResponseEntity.noContent().build();
	}
}
