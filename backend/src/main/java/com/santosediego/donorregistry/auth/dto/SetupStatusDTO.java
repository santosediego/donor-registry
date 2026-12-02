package com.santosediego.donorregistry.auth.dto;

/** Whether the first use setup is still to be done. Says nothing else. */
public record SetupStatusDTO(boolean setupRequired) {
}
