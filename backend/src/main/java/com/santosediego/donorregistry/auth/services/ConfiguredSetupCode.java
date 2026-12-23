package com.santosediego.donorregistry.auth.services;

import java.util.Optional;

import com.santosediego.donorregistry.auth.services.exceptions.InvalidSetupCodeException;

/** The code chosen by whoever runs the system (SETUP_CODE), if there is one. */
public final class ConfiguredSetupCode {

	private final SetupCode code; // null when SETUP_CODE is not set

	private ConfiguredSetupCode(SetupCode code) {
		this.code = code;
	}

	/**
	 * Null or empty means not set. Anything else, even only spaces, must be a well formed code.
	 */
	public static ConfiguredSetupCode from(String value) {
		if (value == null || value.isEmpty()) {
			return new ConfiguredSetupCode(null);
		}
		return new ConfiguredSetupCode(SetupCode.parse(value).orElseThrow(InvalidSetupCodeException::new));
	}

	public Optional<SetupCode> code() {
		return Optional.ofNullable(code);
	}
}
