package com.santosediego.donorregistry.donor.services;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class DonorCsvFormatTest {

	@Test
	@DisplayName("Dado os dígitos de CPF, telefone (10 e 11) e CEP, quando formatados, então ganham a máscara com os zeros à esquerda")
	void masksDocumentsAndPhones() {
		// Arrange
		String cpf = "00000007447";
		String landline = "3432220000";
		String mobile = "34999990000";
		String zipCode = "01310100";

		// Act and Assert
		assertThat(DonorCsvFormat.cpf(cpf)).isEqualTo("000.000.074-47");
		assertThat(DonorCsvFormat.phone(landline)).isEqualTo("(34) 3222-0000");
		assertThat(DonorCsvFormat.phone(mobile)).isEqualTo("(34) 99999-0000");
		assertThat(DonorCsvFormat.zipCode(zipCode)).isEqualTo("01310-100");
	}

	// ＝, ＋, － and ＠ are the full-width = + - @
	@ParameterizedTest
	@ValueSource(strings = { "=1+1", "+55", "-2", "@SOMA(A1)", "\tcom tab", "\rcom CR", "\ncom LF", "＝1",
			"＋1", "－1", "＠x", "'=ja tinha apostrofo", "''-dois apostrofos" })
	@DisplayName("Dado um valor que o Excel executaria como fórmula, quando protegido, então ganha um apóstrofo na frente")
	void prefixesValuesExcelWouldRun(String value) {
		// Act
		String result = DonorCsvFormat.neutralize(value);

		// Assert
		assertThat(result).isEqualTo("'" + value);
	}

	@ParameterizedTest
	@ValueSource(strings = { "", "Maria", "(34) 99999-0000", "000.000.074-47", "A+", "O-", "D'Ávila", "'Zeca'",
			"a=b", " =com espaco antes" })
	@DisplayName("Dado um valor comum, quando protegido, então não muda")
	void keepsOrdinaryValues(String value) {
		// Act
		String result = DonorCsvFormat.neutralize(value);

		// Assert
		assertThat(result).isEqualTo(value);
	}
}
