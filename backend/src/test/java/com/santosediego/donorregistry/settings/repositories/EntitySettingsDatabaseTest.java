package com.santosediego.donorregistry.settings.repositories;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import liquibase.integration.spring.SpringLiquibase;

/**
 * What the migration creates and what the database itself guarantees about tb_entity_settings.
 * Each test runs the real changelog, with the prod context, on a new empty H2 of its own: no Spring
 * application, and nothing another test could have changed.
 */
class EntitySettingsDatabaseTest {

	private JdbcTemplate jdbc;

	private void migrateANewDatabase() throws Exception {
		DriverManagerDataSource dataSource = new DriverManagerDataSource(
				"jdbc:h2:mem:settings_" + UUID.randomUUID() + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1", "sa", "");
		SpringLiquibase liquibase = new SpringLiquibase();
		liquibase.setDataSource(dataSource);
		liquibase.setResourceLoader(new DefaultResourceLoader());
		liquibase.setChangeLog("classpath:db/changelog/db.changelog-master.yaml");
		liquibase.setContexts("prod");
		liquibase.afterPropertiesSet();
		jdbc = new JdbcTemplate(dataSource);
	}

	@AfterEach
	void dropTheDatabase() {
		if (jdbc != null) {
			jdbc.execute("SHUTDOWN");
		}
	}

	@Test
	@DisplayName("E-8: Dado um banco novo em prod, quando a migração roda num fuso diferente de UTC, então há uma linha vazia com created_at em UTC")
	void theMigrationCreatesOneEmptyRowDatedInUtc() throws Exception {
		// Arrange: a time zone 3 hours behind UTC, so a local time would be noticed
		TimeZone original = TimeZone.getDefault();
		Instant before;
		Instant after;
		try {
			TimeZone.setDefault(TimeZone.getTimeZone("America/Sao_Paulo"));
			before = Instant.now().minus(2, ChronoUnit.MINUTES);

			// Act
			migrateANewDatabase();
			after = Instant.now().plus(2, ChronoUnit.MINUTES);
		} finally {
			TimeZone.setDefault(original);
		}

		// Assert
		List<Map<String, Object>> rows = jdbc.queryForList("SELECT name, phone, email, updated_at FROM tb_entity_settings");
		assertThat(rows).hasSize(1);
		assertThat(rows.get(0).values()).containsOnlyNulls();
		LocalDateTime createdAt = jdbc.queryForObject("SELECT created_at FROM tb_entity_settings", LocalDateTime.class);
		assertThat(createdAt.toInstant(ZoneOffset.UTC)).isBetween(before, after);
	}

	@ParameterizedTest(name = "singleton = {0}")
	@CsvSource({ "1,uk_tb_entity_settings_singleton", "2,ck_tb_entity_settings_singleton", "NULL,singleton" })
	@DisplayName("E-8: Dado a linha criada pela migração, quando tenta inserir outra, então o banco recusa")
	void theDatabaseRefusesASecondRow(String singleton, String reason) throws Exception {
		// Arrange
		migrateANewDatabase();

		// Act
		Throwable thrown = catchThrowable(() -> jdbc.update(
				"INSERT INTO tb_entity_settings (singleton, created_at) VALUES (" + singleton + ", CURRENT_TIMESTAMP)"));

		// Assert
		assertThat(thrown).isInstanceOf(DataIntegrityViolationException.class);
		assertThat(thrown.getMessage()).containsIgnoringCase(reason);
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM tb_entity_settings", Integer.class)).isEqualTo(1);
	}
}
