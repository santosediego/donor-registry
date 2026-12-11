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
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import liquibase.integration.spring.SpringLiquibase;

/**
 * What the migration creates and what the database itself guarantees about tb_entity_logo.
 * Each test runs the real changelog, with the prod context, on a new empty H2 of its own.
 */
class EntityLogoDatabaseTest {

	private JdbcTemplate jdbc;

	private void migrateANewDatabase() throws Exception {
		DriverManagerDataSource dataSource = new DriverManagerDataSource(
				"jdbc:h2:mem:logo_" + UUID.randomUUID() + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1", "sa", "");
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
	@DisplayName("L-11: Dado um banco novo em prod, quando a migração roda num fuso diferente de UTC, então há uma linha sem logo com created_at em UTC")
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
		List<Map<String, Object>> rows = jdbc
				.queryForList("SELECT content, content_type, updated_at FROM tb_entity_logo");
		assertThat(rows).hasSize(1);
		assertThat(rows.get(0).values()).containsOnlyNulls();
		LocalDateTime createdAt = jdbc.queryForObject("SELECT created_at FROM tb_entity_logo", LocalDateTime.class);
		assertThat(createdAt.toInstant(ZoneOffset.UTC)).isBetween(before, after);
	}

	static Stream<Arguments> refusedStatements() {
		String insert = "INSERT INTO tb_entity_logo (singleton, created_at) VALUES (%s, CURRENT_TIMESTAMP)";
		return Stream.of(
				refused("segunda linha com singleton 1", insert.formatted("1"), "uk_tb_entity_logo_singleton"),
				refused("segunda linha com singleton 2", insert.formatted("2"), "ck_tb_entity_logo_singleton"),
				refused("segunda linha com singleton nulo", insert.formatted("NULL"), "singleton"),
				// X'89' is one byte, written in hexadecimal
				refused("conteúdo sem tipo", "UPDATE tb_entity_logo SET content = X'89'", "ck_tb_entity_logo_content"),
				refused("tipo sem conteúdo", "UPDATE tb_entity_logo SET content_type = 'image/png'",
						"ck_tb_entity_logo_content"));
	}

	private static Arguments refused(String label, String sql, String reason) {
		return Arguments.of(Named.of(label, sql), reason);
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("refusedStatements")
	@DisplayName("L-11: Dado a linha criada pela migração, quando tenta outra linha ou só metade do logo, então o banco recusa")
	void theDatabaseRefusesASecondRowAndHalfALogo(String sql, String reason) throws Exception {
		// Arrange
		migrateANewDatabase();

		// Act
		Throwable thrown = catchThrowable(() -> jdbc.update(sql));

		// Assert
		assertThat(thrown).isInstanceOf(DataIntegrityViolationException.class);
		assertThat(thrown.getMessage()).containsIgnoringCase(reason);
		assertThat(jdbc.queryForList("SELECT content, content_type FROM tb_entity_logo")).hasSize(1)
				.allSatisfy(row -> assertThat(row.values()).containsOnlyNulls());
	}
}
