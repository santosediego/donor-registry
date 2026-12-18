package com.santosediego.donorregistry.backup.services;

/** The two size limits of the backup, in bytes (see application.properties). */
public record BackupLimits(long maxFileBytes, long maxUncompressedBytes) {
}
