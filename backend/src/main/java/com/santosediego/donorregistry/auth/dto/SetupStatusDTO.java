package com.santosediego.donorregistry.auth.dto;

/**
 * Whether the first use setup is still to be done, and whether the screen may offer to restore a backup
 * (a hint for the front: the restoration route checks by itself). Says nothing else, no counts.
 */
public record SetupStatusDTO(boolean setupRequired, boolean canRestore) {
}
