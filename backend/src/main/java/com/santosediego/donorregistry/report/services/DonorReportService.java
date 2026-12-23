package com.santosediego.donorregistry.report.services;

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.santosediego.donorregistry.donor.dto.DonorDTO;
import com.santosediego.donorregistry.donor.dto.DonorSummaryDTO;
import com.santosediego.donorregistry.donor.entities.Donor;
import com.santosediego.donorregistry.report.dto.DonorIdsDTO;
import com.santosediego.donorregistry.report.dto.DonorReportDTO;
import com.santosediego.donorregistry.donor.repositories.DonorRepository;
import com.santosediego.donorregistry.report.services.exceptions.TooManyDonorsException;
import com.santosediego.donorregistry.donor.services.DonorService;
import com.santosediego.donorregistry.settings.services.SettingsService;

@Service
public class DonorReportService {

	private static final Logger LOG = LoggerFactory.getLogger(DonorReportService.class);

	private final DonorService donors;

	private final DonorRepository repository;

	private final SettingsService settings;

	public DonorReportService(DonorService donors, DonorRepository repository, SettingsService settings) {
		this.donors = donors;
		this.repository = repository;
		this.settings = settings;
	}

	/**
	 * The ids of all the results of a search. It asks the donor list itself (same search rules, same
	 * order) for one more row than the limit: at most 501 rows are read, and the total says if it is over.
	 */
	@Transactional(readOnly = true)
	public DonorIdsDTO findIds(String search) {
		Page<DonorSummaryDTO> page = donors.findAllPaged(search, PageRequest.of(0, ReportLimits.MAX_DONORS + 1));
		if (page.getTotalElements() > ReportLimits.MAX_DONORS) {
			throw new TooManyDonorsException();
		}
		List<Long> ids = page.getContent().stream().map(DonorSummaryDTO::id).toList();
		// Only the count: never a name, a CPF or the ids
		LOG.info("Donor ids listed (count={})", ids.size());
		return new DonorIdsDTO(ids.size(), ids);
	}

	/**
	 * The data of a report. The donors and their addresses come in ONE query, ordered by name and id (not
	 * by the order of the ids). Repeated ids are united; an id that no longer exists is not an error, it
	 * goes to notFound. Nothing is kept in this singleton: every call is independent.
	 */
	@Transactional(readOnly = true)
	public DonorReportDTO generate(List<Long> requested) {
		Set<Long> wanted = new LinkedHashSet<>(requested);
		List<DonorDTO> found = repository.findAllForReport(wanted).stream().map(DonorDTO::new).toList();
		Set<Long> missing = new TreeSet<>(wanted);
		found.forEach(donor -> missing.remove(donor.id()));
		// Only the counts: never a name, a CPF or the ids
		LOG.info("Report generated (count={}, notFound={})", found.size(), missing.size());
		return new DonorReportDTO(Instant.now(), settings.find(), found.size(), found, List.copyOf(missing));
	}
}
