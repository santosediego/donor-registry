package com.santosediego.donorregistry.report.dto;

import java.util.List;

/** The ids of every result of a search, in the order of the donor list. */
public record DonorIdsDTO(int total, List<Long> ids) {
}
