package com.santosediego.donorregistry.report.resources;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.santosediego.donorregistry.report.dto.DonorIdsDTO;
import com.santosediego.donorregistry.report.services.DonorReportService;

/**
 * The URL belongs to the donors, the code to the report: the limit and the error are the report's,
 * and nothing outside "report" may refer to it. The literal path wins over /donors/{id}.
 */
@RestController
@RequestMapping(value = "/donors/ids")
public class DonorIdsResource {

	private final DonorReportService service;

	public DonorIdsResource(DonorReportService service) {
		this.service = service;
	}

	@GetMapping
	public ResponseEntity<DonorIdsDTO> findIds(@RequestParam(value = "search", required = false) String search) {
		return ResponseEntity.ok().body(service.findIds(search));
	}
}
