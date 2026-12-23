package com.santosediego.donorregistry.donor.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * One line of the CSV export, read straight from the database (donor LEFT JOIN address, so the
 * address fields are null without one). Codes and digits as stored: DonorCsvFormat formats them.
 * The id is only the paging key and does not go to the file.
 */
public record DonorExportDTO(Long id, String name, String cpf, String rg, LocalDate birthDate, String gender,
		String bloodType, BigDecimal weight, String maritalStatus, String phone, String street, String number,
		String complement, String neighborhood, String zipCode, String city, String state) {

	// The default toString of a record prints every field: personal data must not reach a log
	@Override
	public String toString() {
		return "DonorExportDTO[content omitted]";
	}
}
