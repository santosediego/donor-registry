package com.santosediego.donorregistry.report.services;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.santosediego.donorregistry.dto.DonorSummaryDTO;
import com.santosediego.donorregistry.report.dto.DonorIdsDTO;
import com.santosediego.donorregistry.report.services.exceptions.TooManyDonorsException;
import com.santosediego.donorregistry.services.DonorService;

@Service
public class DonorReportService {

	private static final Logger LOG = LoggerFactory.getLogger(DonorReportService.class);

	private final DonorService donors;

	public DonorReportService(DonorService donors) {
		this.donors = donors;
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
}
