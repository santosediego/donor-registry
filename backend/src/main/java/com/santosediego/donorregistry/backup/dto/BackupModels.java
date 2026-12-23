package com.santosediego.donorregistry.backup.dto;

import java.math.BigDecimal;

/**
 * The JSON of the backup, as read. Every date is text (ISO 8601) and is checked by the restorer: a bad
 * value becomes a message about the record, not an error of the JSON library. A record prints every
 * field, so each one hides its content (this is personal data and a hash).
 */
public final class BackupModels {

	private BackupModels() {
	}

	public record Administrator(String username, String passwordHash, String recoveryCodeHash, String createdAt,
			String updatedAt) {
		@Override
		public String toString() {
			return "Administrator[content omitted]";
		}
	}

	public record Settings(String name, String phone, String email, String createdAt, String updatedAt) {
		@Override
		public String toString() {
			return "Settings[content omitted]";
		}
	}

	public record Logo(String contentType, String content, String createdAt, String updatedAt) {
		@Override
		public String toString() {
			return "Logo[content omitted]";
		}
	}

	public record Address(String street, String number, String complement, String neighborhood, String zipCode,
			String city, String state) {
		@Override
		public String toString() {
			return "Address[content omitted]";
		}
	}

	public record Donor(String name, String cpf, String rg, String birthDate, String gender, String maritalStatus,
			String bloodType, String phone, BigDecimal weight, String createdAt, String updatedAt, Address address) {
		@Override
		public String toString() {
			return "Donor[content omitted]";
		}
	}

	public record Counts(int donors, int addresses, int logo) {
	}
}
