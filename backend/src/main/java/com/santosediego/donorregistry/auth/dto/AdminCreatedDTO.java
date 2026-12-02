package com.santosediego.donorregistry.auth.dto;

/** The answer to a created administrator: only the id. Never the username, the password or the hash. */
public record AdminCreatedDTO(Long id) {
}
