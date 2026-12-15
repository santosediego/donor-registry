package com.santosediego.donorregistry.report.dto;

import java.util.List;

import com.santosediego.donorregistry.report.services.ReportLimits;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** The donors chosen for a report. The limit counts the list as it arrives, repeated ids included. */
public record ReportRequestDTO(
		@NotEmpty(message = "Informe pelo menos um id.")
		@Size(max = ReportLimits.MAX_DONORS, message = "O relatório aceita até 500 doadores.")
		List<@NotNull(message = "O id é obrigatório.") @Positive(message = "O id deve ser positivo.") Long> ids) {
}
