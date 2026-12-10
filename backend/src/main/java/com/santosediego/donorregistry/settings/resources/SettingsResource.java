package com.santosediego.donorregistry.settings.resources;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.santosediego.donorregistry.settings.dto.SettingsDTO;
import com.santosediego.donorregistry.settings.dto.SettingsRequestDTO;
import com.santosediego.donorregistry.settings.services.SettingsService;

import jakarta.validation.Valid;

/** Both routes need a login: they are not in the public list of SecurityConfig. */
@RestController
@RequestMapping(value = "/settings")
public class SettingsResource {

	private final SettingsService service;

	public SettingsResource(SettingsService service) {
		this.service = service;
	}

	@GetMapping
	public ResponseEntity<SettingsDTO> find() {
		return ResponseEntity.ok().body(service.find());
	}

	@PutMapping
	public ResponseEntity<SettingsDTO> update(@Valid @RequestBody SettingsRequestDTO dto) {
		return ResponseEntity.ok().body(service.update(dto));
	}
}
