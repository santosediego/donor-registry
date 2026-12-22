package com.santosediego.donorregistry.backup;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashSet;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import com.santosediego.donorregistry.backup.services.BackupJson;
import com.santosediego.donorregistry.backup.services.BackupRestorer;
import com.santosediego.donorregistry.backup.services.exceptions.BackupInvalidContentException;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;

class BackupRestorerTest {

	// Fictitious data: only what the restorer reads before it validates the donor
	private static final String BACKUP = """
			{"format":"donor-registry-backup","formatVersion":1,"createdAt":"2026-01-01T00:00:00Z",
			"administrator":{"username":"admin","passwordHash":"$argon2id$ficticio",
			"createdAt":"2026-01-01T00:00:00Z"},
			"settings":{},"logo":null,
			"donors":[{"createdAt":"2026-01-01T00:00:00Z"}],
			"counts":{"donors":1,"addresses":0,"logo":0}}
			""";

	@Test
	@DisplayName("Dado um doador com várias violações em qualquer ordem, quando restaura, então os problemas vêm ordenados pela mensagem")
	void sortsTheProblemsOfADonor() {
		// Arrange
		Validator validator = mock(Validator.class);
		Set<ConstraintViolation<Object>> violations = new LinkedHashSet<>();
		violations.add(violation("c"));
		violations.add(violation("a"));
		violations.add(violation("b"));
		when(validator.validate(any())).thenReturn(violations);
		BackupRestorer restorer = new BackupRestorer(mock(JdbcTemplate.class), validator, new BackupJson());

		// Act
		BackupInvalidContentException refusal = catchThrowableOfType(BackupInvalidContentException.class,
				() -> restorer.restore(new ByteArrayInputStream(BACKUP.getBytes(StandardCharsets.UTF_8))));

		// Assert
		assertThat(refusal.getProblems()).containsExactly("doador 1: a", "doador 1: b", "doador 1: c");
	}

	private static ConstraintViolation<Object> violation(String message) {
		ConstraintViolation<Object> violation = mock();
		when(violation.getMessage()).thenReturn(message);
		return violation;
	}
}
