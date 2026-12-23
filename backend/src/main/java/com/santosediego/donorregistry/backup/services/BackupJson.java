package com.santosediego.donorregistry.backup.services;

import org.springframework.stereotype.Component;

import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * The JSON reader and writer of the backup, apart from the one of the API: the file must not change
 * when the API's settings do (dates, null handling, the module that refuses U+0000).
 */
@Component
public class BackupJson {

	// The restorer reads one value after another from the same parser: what follows a value is the next one,
	// not a trailing token. The file is already authenticated; its structure is checked token by token.
	private final JsonMapper mapper = JsonMapper.builder().disable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
			.build();

	public JsonMapper mapper() {
		return mapper;
	}
}
