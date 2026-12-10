package com.santosediego.donorregistry.settings.repositories;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.santosediego.donorregistry.settings.entities.EntitySettings;

public interface EntitySettingsRepository extends JpaRepository<EntitySettings, Long> {

	/** The only row, whatever its id is. */
	Optional<EntitySettings> findFirstByOrderByIdAsc();
}
