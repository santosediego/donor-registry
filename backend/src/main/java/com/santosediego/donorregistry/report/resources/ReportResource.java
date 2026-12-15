package com.santosediego.donorregistry.report.resources;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.santosediego.donorregistry.report.dto.DonorReportDTO;
import com.santosediego.donorregistry.report.dto.ReportRequestDTO;
import com.santosediego.donorregistry.report.services.DonorReportService;

import jakarta.validation.Valid;

@RestController
@RequestMapping(value = "/reports/donors")
public class ReportResource {

	private final DonorReportService service;

	public ReportResource(DonorReportService service) {
		this.service = service;
	}

	// A POST because of the list of ids, but it reads only: nothing is created or stored
	@PostMapping
	public ResponseEntity<DonorReportDTO> generate(@Valid @RequestBody ReportRequestDTO request) {
		return ResponseEntity.ok().body(service.generate(request.ids()));
	}
}
