package com.santosediego.donorregistry.backup;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/**
 * The backup writes its columns by hand (plain SQL, to keep the dates). A column added to one of these
 * tables by a new migration would be left out of the backup in silence: this test fails when the columns
 * of the database are not exactly the ones written below. When it fails, put the new column in the
 * backup (BackupSnapshot, BackupRestorer, BackupModels) and then here, or say here why it is left out.
 */
@SpringBootTest
@ActiveProfiles("test")
class BackupColumnsCoverageTest {

	/** Table -> columns the backup saves and restores. */
	private static final Map<String, Set<String>> SAVED = Map.of(
			"TB_DONOR", Set.of("NAME", "CPF", "RG", "BIRTH_DATE", "GENDER", "MARITAL_STATUS", "BLOOD_TYPE", "PHONE",
					"WEIGHT", "CREATED_AT", "UPDATED_AT"),
			"TB_ADDRESS", Set.of("STREET", "STREET_NUMBER", "COMPLEMENT", "NEIGHBORHOOD", "ZIP_CODE", "CITY", "STATE"),
			"TB_USER_ACCOUNT", Set.of("USERNAME", "PASSWORD_HASH", "RECOVERY_CODE_HASH", "CREATED_AT", "UPDATED_AT"),
			"TB_ENTITY_SETTINGS", Set.of("NAME", "PHONE", "EMAIL", "CREATED_AT", "UPDATED_AT"),
			"TB_ENTITY_LOGO", Set.of("CONTENT", "CONTENT_TYPE", "CREATED_AT", "UPDATED_AT"));

	/** Columns left out on purpose: the ids are generated again (the address is tied to the donor by the CPF) and singleton is a default. */
	private static final Set<String> LEFT_OUT = Set.of("ID", "SINGLETON", "DONOR_ID");

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	@DisplayName("B-1: Dado as tabelas do sistema, quando lista as colunas, então todas estão no backup ou foram deixadas de fora de propósito")
	void everyColumnIsSavedOrLeftOutOnPurpose() {
		// Arrange
		Set<String> unknown = new TreeSet<>();

		// Act
		for (Map.Entry<String, Set<String>> table : SAVED.entrySet()) {
			Set<String> columns = new TreeSet<>(jdbc.queryForList(
					"SELECT column_name FROM information_schema.columns WHERE UPPER(table_name) = ? AND UPPER(table_schema) = 'PUBLIC'",
					String.class, table.getKey()).stream().map(String::toUpperCase).toList());
			columns.removeAll(table.getValue());
			columns.removeAll(LEFT_OUT);
			columns.forEach(column -> unknown.add(table.getKey() + "." + column));
		}

		// Assert
		assertThat(unknown).as("columns that the backup does not know").isEmpty();
	}
}
