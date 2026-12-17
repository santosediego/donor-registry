package com.santosediego.donorregistry.backup.dto;

/** What the restoration did, in counts only. */
public record BackupRestoreResult(int donors, int withAddress) {
}
