package com.santosediego.donorregistry.settings.services;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.santosediego.donorregistry.settings.dto.LogoDTO;
import com.santosediego.donorregistry.settings.entities.EntityLogo;
import com.santosediego.donorregistry.settings.repositories.EntityLogoRepository;
import com.santosediego.donorregistry.settings.services.exceptions.LogoNotFoundException;
import com.santosediego.donorregistry.settings.services.exceptions.LogoRowMissingException;
import com.santosediego.donorregistry.settings.services.validation.LogoImageValidator;

@Service
public class LogoService {

	private static final Logger LOG = LoggerFactory.getLogger(LogoService.class);

	private final EntityLogoRepository repository;
	private final LogoImageValidator validator;

	public LogoService(EntityLogoRepository repository, LogoImageValidator validator) {
		this.repository = repository;
		this.validator = validator;
	}

	@Transactional(readOnly = true)
	public LogoDTO find() {
		EntityLogo entity = theRow();
		if (entity.getContent() == null) {
			throw new LogoNotFoundException();
		}
		return new LogoDTO(entity);
	}

	// No version check: with one administrator, the last write wins
	@Transactional
	public void replace(byte[] content) {
		// Before touching the row: a refused file leaves the current logo as it was
		String contentType = validator.validate(content);
		EntityLogo entity = theRow();
		entity.setContent(content);
		entity.setContentType(contentType);
		repository.save(entity);
		LOG.info("Logo updated");
	}

	/** Also succeeds when there was no logo. */
	@Transactional
	public void remove() {
		EntityLogo entity = theRow();
		entity.setContent(null);
		entity.setContentType(null);
		repository.save(entity);
		LOG.info("Logo removed");
	}

	private EntityLogo theRow() {
		return repository.findFirstByOrderByIdAsc().orElseThrow(LogoRowMissingException::new);
	}
}
