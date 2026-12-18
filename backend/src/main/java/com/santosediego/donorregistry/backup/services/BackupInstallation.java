package com.santosediego.donorregistry.backup.services;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import com.santosediego.donorregistry.auth.repositories.UserAccountRepository;
import com.santosediego.donorregistry.auth.services.RestoreAvailability;

/** What the database already holds, answered without reading any row. */
@Component
public class BackupInstallation implements RestoreAvailability {

	private final JdbcTemplate jdbc;
	private final UserAccountRepository accounts;

	public BackupInstallation(JdbcTemplate jdbc, UserAccountRepository accounts) {
		this.jdbc = jdbc;
		this.accounts = accounts;
	}

	public boolean hasDonors() {
		return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM tb_donor)", Boolean.class));
	}

	/** A new installation: no administrator and no donor. */
	@Override
	public boolean canRestore() {
		return accounts.count() == 0 && !hasDonors();
	}
}
