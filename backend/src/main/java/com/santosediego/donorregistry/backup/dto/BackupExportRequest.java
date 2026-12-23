package com.santosediego.donorregistry.backup.dto;

/** Body of POST /backup/export. A record prints every field: the password must never reach a log. */
public record BackupExportRequest(String password, String confirmation) {

	@Override
	public String toString() {
		return "BackupExportRequest[content omitted]";
	}
}
