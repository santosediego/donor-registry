package com.santosediego.donorregistry.backup.services;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** What the database already holds, answered without reading any row. */
@Component
public class BackupInstallation {

	private final JdbcTemplate jdbc;

	public BackupInstallation(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	public boolean hasDonors() {
		return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM tb_donor)", Boolean.class));
	}
}
