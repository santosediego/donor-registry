package com.santosediego.donorregistry.settings.services;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.santosediego.donorregistry.settings.dto.SettingsDTO;
import com.santosediego.donorregistry.settings.dto.SettingsRequestDTO;
import com.santosediego.donorregistry.settings.entities.EntitySettings;
import com.santosediego.donorregistry.settings.repositories.EntitySettingsRepository;
import com.santosediego.donorregistry.settings.services.exceptions.SettingsRowMissingException;

@Service
public class SettingsService {

	private static final Logger LOG = LoggerFactory.getLogger(SettingsService.class);

	private final EntitySettingsRepository repository;

	public SettingsService(EntitySettingsRepository repository) {
		this.repository = repository;
	}

	@Transactional(readOnly = true)
	public SettingsDTO find() {
		return new SettingsDTO(theRow());
	}

	// Replaces everything. No version check: with one administrator, the last write wins
	@Transactional
	public SettingsDTO update(SettingsRequestDTO dto) {
		EntitySettings entity = theRow();
		copyDtoToEntity(dto, entity);
		// Flush now so @PreUpdate has run and the response carries the new updatedAt
		entity = repository.saveAndFlush(entity);
		// Never the values: they may be personal data
		LOG.info("Settings updated");
		return new SettingsDTO(entity);
	}

	private EntitySettings theRow() {
		return repository.findFirstByOrderByIdAsc().orElseThrow(SettingsRowMissingException::new);
	}

	private void copyDtoToEntity(SettingsRequestDTO dto, EntitySettings entity) {
		entity.setName(dto.name());
		entity.setPhone(dto.phone());
		entity.setEmail(dto.email());
	}
}
