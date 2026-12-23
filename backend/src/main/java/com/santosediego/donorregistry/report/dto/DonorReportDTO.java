package com.santosediego.donorregistry.report.dto;

import java.time.Instant;
import java.util.List;

import com.santosediego.donorregistry.donor.dto.DonorDTO;
import com.santosediego.donorregistry.settings.dto.SettingsDTO;

/** The data of the printed report. The front builds the page; nothing is stored. */
public record DonorReportDTO(
		Instant issuedAt,
		SettingsDTO entity,
		int total,
		List<DonorDTO> donors,
		List<Long> notFound) {

	// The default toString of a record prints every value, and the donors are personal data
	@Override
	public String toString() {
		return "DonorReportDTO[hidden]";
	}
}
