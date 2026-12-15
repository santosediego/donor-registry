package com.santosediego.donorregistry.dto;

/** inserted: new donors saved. skipped: lines whose CPF was already registered. */
public record DonorImportResultDTO(int inserted, int skipped) {
}
