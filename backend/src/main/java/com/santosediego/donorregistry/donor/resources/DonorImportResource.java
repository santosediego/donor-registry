package com.santosediego.donorregistry.donor.resources;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.santosediego.donorregistry.donor.dto.DonorImportResultDTO;
import com.santosediego.donorregistry.donor.dto.DonorRequestDTO;
import com.santosediego.donorregistry.donor.services.DonorCsvReader;
import com.santosediego.donorregistry.donor.services.DonorImportService;

/** Needs a login and the CSRF token: the route is not in the public list of SecurityConfig. */
@RestController
@RequestMapping(value = "/donors/import")
public class DonorImportResource {

	private static final Logger LOG = LoggerFactory.getLogger(DonorImportResource.class);

	private final DonorCsvReader reader;
	private final DonorImportService service;

	public DonorImportResource(DonorCsvReader reader, DonorImportService service) {
		this.reader = reader;
		this.service = service;
	}

	// Only the bytes are taken from the upload: its name and declared type are ignored
	@PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ResponseEntity<DonorImportResultDTO> importFile(@RequestPart("file") MultipartFile file)
			throws IOException {
		List<DonorRequestDTO> donors;
		// The whole file is read and validated before the transaction starts
		try (InputStream input = file.getInputStream()) {
			donors = reader.read(input);
		}
		DonorImportResultDTO result = service.importDonors(donors);
		// After the commit, and only counts
		LOG.info("Donors imported (inserted={}, skipped={})", result.inserted(), result.skipped());
		return ResponseEntity.ok().body(result);
	}
}
