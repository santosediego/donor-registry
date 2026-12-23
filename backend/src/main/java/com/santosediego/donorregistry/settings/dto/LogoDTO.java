package com.santosediego.donorregistry.settings.dto;

import com.santosediego.donorregistry.settings.entities.EntityLogo;

/** The stored logo: the bytes as they were sent, and the type detected from them. */
public record LogoDTO(
		byte[] content,
		String contentType) {

	public LogoDTO(EntityLogo entity) {
		this(entity.getContent(), entity.getContentType());
	}

	// The image must not reach a log
	@Override
	public String toString() {
		return "LogoDTO[hidden]";
	}
}
