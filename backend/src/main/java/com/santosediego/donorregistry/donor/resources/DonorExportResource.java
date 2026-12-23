package com.santosediego.donorregistry.donor.resources;

import java.time.LocalDate;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.santosediego.donorregistry.donor.services.DonorCsvExportService;

import jakarta.servlet.http.HttpServletResponse;

/**
 * The literal path /donors/export wins over /donors/{id} of DonorResource. The file is written
 * straight into the response, in the request thread.
 */
@RestController
@RequestMapping(value = "/donors/export")
public class DonorExportResource {

	private final DonorCsvExportService service;

	public DonorExportResource(DonorCsvExportService service) {
		this.service = service;
	}

	@GetMapping
	public void export(HttpServletResponse response) {
		service.export(() -> {
			response.setContentType("text/csv; charset=UTF-8");
			// The name comes from the server only (date in the server time zone)
			response.setHeader(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
					.filename("doadores-" + LocalDate.now() + ".csv").build().toString());
			return response.getOutputStream();
		});
	}
}
