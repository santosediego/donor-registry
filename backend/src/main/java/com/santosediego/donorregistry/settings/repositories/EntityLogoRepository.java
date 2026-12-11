package com.santosediego.donorregistry.settings.repositories;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.santosediego.donorregistry.settings.entities.EntityLogo;

public interface EntityLogoRepository extends JpaRepository<EntityLogo, Long> {

	/** The only row, whatever its id is. Loads the image. */
	Optional<EntityLogo> findFirstByOrderByIdAsc();

	/** Whether there is a logo, answered by the database without reading the image. */
	boolean existsByContentTypeIsNotNull();
}
