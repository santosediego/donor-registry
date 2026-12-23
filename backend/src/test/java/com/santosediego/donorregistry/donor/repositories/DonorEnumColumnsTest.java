package com.santosediego.donorregistry.donor.repositories;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import com.santosediego.donorregistry.donor.entities.enums.BloodType;
import com.santosediego.donorregistry.donor.entities.enums.Gender;
import com.santosediego.donorregistry.donor.entities.enums.MaritalStatus;
import com.santosediego.donorregistry.support.ApiTestSupport;
import com.santosediego.donorregistry.support.DonorDatabase;
import com.santosediego.donorregistry.support.TestCpf;

import tools.jackson.databind.json.JsonMapper;

/**
 * CHECK constraints on the enum columns of tb_donor. Writes with plain SQL, so it is the database that
 * accepts or rejects (the API validation is not involved). Donor cleanup comes from ApiTestSupport.
 */
class DonorEnumColumnsTest extends ApiTestSupport {

	private final JdbcTemplate jdbc;
	private final DonorDatabase db;

	@Autowired
	DonorEnumColumnsTest(MockMvc mockMvc, DonorRepository repository, JsonMapper jsonMapper, JdbcTemplate jdbc) {
		super(mockMvc, repository, jsonMapper);
		this.jdbc = jdbc;
		this.db = new DonorDatabase(repository, jdbc);
	}

	@ParameterizedTest(name = "{0} = {1}")
	@CsvSource({ "gender, XX", "marital_status, XXX", "blood_type, XXX" })
	@DisplayName("Dado um código que não existe na lista, quando grava no banco, então o banco recusa")
	void databaseRejectsUnknownCode(String column, String code) {
		// Arrange
		Long id = db.saveDonorWithoutAddress(TestCpf.next()).getId();
		String before = read(column, id);

		// Act
		Throwable thrown = catchThrowable(() -> write(column, code, id));

		// Assert
		assertThat(thrown).isInstanceOf(DataIntegrityViolationException.class);
		String reason = NestedExceptionUtils.getMostSpecificCause(thrown).getMessage();
		assertThat(reason.toLowerCase(Locale.ROOT)).contains("ck_tb_donor_" + column);
		assertThat(read(column, id)).isEqualTo(before);
	}

	@ParameterizedTest(name = "{0} = {1}")
	@MethodSource("enumCodes")
	@DisplayName("Dado um código de um enum, quando grava no banco, então é aceito")
	void databaseAcceptsEveryEnumCode(String column, String code) {
		// Arrange
		Long id = db.saveDonorWithoutAddress(TestCpf.next()).getId();

		// Act
		write(column, code, id);

		// Assert
		assertThat(read(column, id)).isEqualTo(code);
	}

	@ParameterizedTest(name = "{0} nulo")
	@ValueSource(strings = { "marital_status", "blood_type" })
	@DisplayName("Dado um campo opcional nulo, quando grava no banco, então é aceito")
	void databaseAcceptsNullInOptionalColumn(String column) {
		// Arrange
		Long id = db.saveDonorWithoutAddress(TestCpf.next()).getId();

		// Act
		write(column, null, id);

		// Assert
		assertThat(read(column, id)).isNull();
	}

	// Taken from the enums on purpose: a new value without its changeSet makes this test fail
	static Stream<Arguments> enumCodes() {
		return Stream.of(
				Arrays.stream(Gender.values()).map(value -> Arguments.of("gender", value.getId())),
				Arrays.stream(MaritalStatus.values()).map(value -> Arguments.of("marital_status", value.getId())),
				Arrays.stream(BloodType.values()).map(value -> Arguments.of("blood_type", value.getId())))
				.flatMap(codes -> codes);
	}

	// Column names come from the test itself, never from outside
	private void write(String column, String code, Long id) {
		jdbc.update("UPDATE tb_donor SET " + column + " = ? WHERE id = ?", code, id);
	}

	private String read(String column, Long id) {
		return jdbc.queryForObject("SELECT " + column + " FROM tb_donor WHERE id = ?", String.class, id);
	}
}
