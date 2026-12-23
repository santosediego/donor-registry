package com.santosediego.donorregistry.donor.services;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import com.santosediego.donorregistry.donor.dto.DonorExportDTO;
import com.santosediego.donorregistry.donor.entities.enums.BloodType;
import com.santosediego.donorregistry.donor.entities.enums.Gender;
import com.santosediego.donorregistry.donor.entities.enums.MaritalStatus;

/**
 * The columns of the donor CSV and how each value is written, for Brazilian Excel. The rules are in
 * docs/PLANO.md (section CSV): the import has to undo them.
 */
final class DonorCsvFormat {

	static final String[] HEADER = { "Nome", "CPF", "RG", "Data de nascimento", "Gênero", "Tipo sanguíneo",
			"Peso (kg)", "Estado civil", "Telefone", "Logradouro", "Número", "Complemento", "Bairro", "CEP",
			"Cidade", "UF" };

	/** The DonorRequestDTO property of each column of HEADER, in the same order (used by the import). */
	static final String[] FIELDS = { "name", "cpf", "rg", "birthDate", "gender", "bloodType", "weight",
			"maritalStatus", "phone", "address.street", "address.number", "address.complement",
			"address.neighborhood", "address.zipCode", "address.city", "address.state" };

	private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/uuuu");

	/*
	 * A cell Excel could run as a formula: it starts with = + - @, tab, CR, LF or a full-width variant
	 * of = + - @ (U+FF1D, U+FF0B, U+FF0D, U+FF20). Leading apostrophes are part of the match, so the
	 * rule can be undone without loss: one apostrophe is added here and exactly one removed on import.
	 */
	private static final Pattern FORMULA = Pattern.compile("'*[=+\\-@\\t\\r\\n\\x{FF1D}\\x{FF0B}\\x{FF0D}\\x{FF20}]");

	private DonorCsvFormat() {
	}

	/** The cells of one donor, in the order of HEADER. A missing value is an empty cell. */
	static Object[] cells(DonorExportDTO donor) {
		return Stream.of(
				donor.name(),
				cpf(donor.cpf()),
				donor.rg(),
				date(donor.birthDate()),
				donor.gender() == null ? null : Gender.fromId(donor.gender()).getDescription(),
				donor.bloodType() == null ? null : BloodType.fromId(donor.bloodType()).getDescription(),
				weight(donor.weight()),
				donor.maritalStatus() == null ? null : MaritalStatus.fromId(donor.maritalStatus()).getDescription(),
				phone(donor.phone()),
				donor.street(),
				donor.number(),
				donor.complement(),
				donor.neighborhood(),
				zipCode(donor.zipCode()),
				donor.city(),
				donor.state())
				// Every column goes through the formula protection, so none can be forgotten
				.map(value -> value == null ? "" : neutralize(value))
				.toArray();
	}

	static String neutralize(String value) {
		return FORMULA.matcher(value).lookingAt() ? "'" + value : value;
	}

	/** Undoes neutralize: a protected value loses exactly one apostrophe; any other stays as it is. */
	static String unprotect(String value) {
		return value.startsWith("'") && FORMULA.matcher(value).lookingAt() ? value.substring(1) : value;
	}

	// The masks turn the digits into text, so Excel keeps the leading zeros.
	// A value of an unexpected size is written as it is stored: nothing is lost or made up.
	static String cpf(String digits) {
		return digits != null && digits.length() == 11
				? digits.substring(0, 3) + "." + digits.substring(3, 6) + "." + digits.substring(6, 9) + "-"
						+ digits.substring(9)
				: digits;
	}

	static String phone(String digits) {
		if (digits == null || (digits.length() != 10 && digits.length() != 11)) {
			return digits;
		}
		int dash = digits.length() - 4;
		return "(" + digits.substring(0, 2) + ") " + digits.substring(2, dash) + "-" + digits.substring(dash);
	}

	static String zipCode(String digits) {
		return digits != null && digits.length() == 8 ? digits.substring(0, 5) + "-" + digits.substring(5) : digits;
	}

	private static String date(LocalDate date) {
		return date == null ? null : DATE.format(date);
	}

	private static String weight(BigDecimal weight) {
		return weight == null ? null : weight.setScale(1, RoundingMode.HALF_UP).toPlainString().replace('.', ',');
	}
}
