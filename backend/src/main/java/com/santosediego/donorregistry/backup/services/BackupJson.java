package com.santosediego.donorregistry.backup.services;

import org.springframework.stereotype.Component;

import tools.jackson.databind.json.JsonMapper;

/**
 * The JSON reader and writer of the backup, apart from the one of the API: the file must not change
 * when the API's settings do (dates, null handling, the module that refuses U+0000).
 */
@Component
public class BackupJson {

	private final JsonMapper mapper = JsonMapper.builder().build();

	public JsonMapper mapper() {
		return mapper;
	}
}
