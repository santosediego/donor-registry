package com.santosediego.donorregistry.settings.dto;

import java.time.Instant;

import com.santosediego.donorregistry.settings.entities.EntitySettings;

/** The settings as the API returns them. No id: there is only one. */
public record SettingsDTO(
		String name,
		String phone,
		String email,
		Instant updatedAt) {

	public SettingsDTO(EntitySettings entity) {
		this(entity.getName(), entity.getPhone(), entity.getEmail(), entity.getUpdatedAt());
	}

	// The default toString of a record prints every value, and these must not reach a log
	@Override
	public String toString() {
		return "SettingsDTO[hidden]";
	}
}
