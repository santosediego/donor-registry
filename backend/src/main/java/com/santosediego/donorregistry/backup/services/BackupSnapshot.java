package com.santosediego.donorregistry.backup.services;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Base64;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.core.JsonGenerator;

/**
 * Writes every row of the backup as JSON, in ONE transaction at REPEATABLE_READ (a snapshot in
 * PostgreSQL): a donor created while the file is being written is either in all of it or in none. The rows
 * are streamed (a fetch size of 500, never a list of everything). The counts come LAST, from what was
 * really written, so the file does not depend on a separate COUNT. Ids are not written: see BackupRestorer.
 * Plain SQL on purpose, so the timestamps are the ones in the columns (the entities rewrite them).
 */
@Component
public class BackupSnapshot {

	private static final int FETCH_SIZE = 500;

	private static final String ADMINISTRATOR = "SELECT username, password_hash, recovery_code_hash, created_at, "
			+ "updated_at FROM tb_user_account ORDER BY id LIMIT 1";
	private static final String SETTINGS = "SELECT name, phone, email, created_at, updated_at FROM "
			+ "tb_entity_settings ORDER BY id LIMIT 1";
	private static final String LOGO = "SELECT content, content_type, created_at, updated_at FROM tb_entity_logo "
			+ "WHERE content IS NOT NULL ORDER BY id LIMIT 1";
	private static final String DONORS = "SELECT d.name, d.cpf, d.rg, d.birth_date, d.gender, d.marital_status, "
			+ "d.blood_type, d.phone, d.weight, d.created_at, d.updated_at, a.id AS address_id, a.street, "
			+ "a.street_number, a.complement, a.neighborhood, a.zip_code, a.city, a.state "
			+ "FROM tb_donor d LEFT JOIN tb_address a ON a.donor_id = d.id ORDER BY d.id";

	private final JdbcTemplate jdbc;

	public BackupSnapshot(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	/** What was written, to be shown in the log (counts only). */
	public record Written(int donors, int addresses, int logo) {
	}

	@Transactional(isolation = Isolation.REPEATABLE_READ, readOnly = true)
	public Written write(JsonGenerator out) {
		out.writeStartObject();
		text(out, "format", BackupFormat.NAME);
		out.writeName("formatVersion");
		out.writeNumber(BackupHeader.CURRENT_VERSION);
		text(out, "createdAt", Instant.now().truncatedTo(ChronoUnit.SECONDS).toString());
		writeAdministrator(out);
		writeSettings(out);
		int logo = writeLogo(out);
		int[] donorsAndAddresses = writeDonors(out);
		out.writeName("counts");
		out.writeStartObject();
		out.writeName("donors");
		out.writeNumber(donorsAndAddresses[0]);
		out.writeName("addresses");
		out.writeNumber(donorsAndAddresses[1]);
		out.writeName("logo");
		out.writeNumber(logo);
		out.writeEndObject();
		out.writeEndObject();
		return new Written(donorsAndAddresses[0], donorsAndAddresses[1], logo);
	}

	private void writeAdministrator(JsonGenerator out) {
		out.writeName("administrator");
		int[] found = { 0 };
		jdbc.query(ADMINISTRATOR, (ResultSet rs) -> {
			found[0]++;
			out.writeStartObject();
			text(out, "username", rs.getString("username"));
			text(out, "passwordHash", rs.getString("password_hash"));
			text(out, "recoveryCodeHash", rs.getString("recovery_code_hash"));
			text(out, "createdAt", instant(rs, "created_at"));
			text(out, "updatedAt", instant(rs, "updated_at"));
			out.writeEndObject();
		});
		if (found[0] == 0) {
			// The export is behind the login: a system without administrator is a broken one, not a backup to make
			throw new IllegalStateException("There is no administrator to put in the backup.");
		}
	}

	private void writeSettings(JsonGenerator out) {
		out.writeName("settings");
		out.writeStartObject();
		jdbc.query(SETTINGS, (ResultSet rs) -> {
			text(out, "name", rs.getString("name"));
			text(out, "phone", rs.getString("phone"));
			text(out, "email", rs.getString("email"));
			text(out, "createdAt", instant(rs, "created_at"));
			text(out, "updatedAt", instant(rs, "updated_at"));
		});
		out.writeEndObject();
	}

	// 1 when there is a logo; the logo is at most 1 MB, so reading it whole is fine
	private int writeLogo(JsonGenerator out) {
		out.writeName("logo");
		int[] written = { 0 };
		jdbc.query(LOGO, (ResultSet rs) -> {
			out.writeStartObject();
			text(out, "contentType", rs.getString("content_type"));
			text(out, "content", Base64.getEncoder().encodeToString(rs.getBytes("content")));
			text(out, "createdAt", instant(rs, "created_at"));
			text(out, "updatedAt", instant(rs, "updated_at"));
			out.writeEndObject();
			written[0] = 1;
		});
		if (written[0] == 0) {
			out.writeNull();
		}
		return written[0];
	}

	private int[] writeDonors(JsonGenerator out) {
		out.writeName("donors");
		out.writeStartArray();
		int[] counts = new int[2];
		jdbc.query(con -> {
			PreparedStatement statement = con.prepareStatement(DONORS);
			statement.setFetchSize(FETCH_SIZE);
			return statement;
		}, (ResultSet rs) -> {
			out.writeStartObject();
			text(out, "name", rs.getString("name"));
			text(out, "cpf", rs.getString("cpf"));
			text(out, "rg", rs.getString("rg"));
			text(out, "birthDate", rs.getObject("birth_date", java.time.LocalDate.class).toString());
			text(out, "gender", rs.getString("gender"));
			text(out, "maritalStatus", rs.getString("marital_status"));
			text(out, "bloodType", rs.getString("blood_type"));
			text(out, "phone", rs.getString("phone"));
			out.writeName("weight");
			BigDecimal weight = rs.getBigDecimal("weight");
			if (weight == null) {
				out.writeNull();
			} else {
				out.writeNumber(weight);
			}
			text(out, "createdAt", instant(rs, "created_at"));
			text(out, "updatedAt", instant(rs, "updated_at"));
			out.writeName("address");
			if (rs.getObject("address_id") == null) {
				out.writeNull();
			} else {
				writeAddress(out, rs);
				counts[1]++;
			}
			out.writeEndObject();
			counts[0]++;
		});
		out.writeEndArray();
		return counts;
	}

	private static void writeAddress(JsonGenerator out, ResultSet rs) throws SQLException {
		out.writeStartObject();
		text(out, "street", rs.getString("street"));
		text(out, "number", rs.getString("street_number"));
		text(out, "complement", rs.getString("complement"));
		text(out, "neighborhood", rs.getString("neighborhood"));
		text(out, "zipCode", rs.getString("zip_code"));
		text(out, "city", rs.getString("city"));
		text(out, "state", rs.getString("state"));
		out.writeEndObject();
	}

	private static void text(JsonGenerator out, String name, String value) {
		out.writeName(name);
		if (value == null) {
			out.writeNull();
		} else {
			out.writeString(value);
		}
	}

	// TIMESTAMP columns hold UTC without a zone (see application.properties): read them as such
	private static String instant(ResultSet rs, String column) throws SQLException {
		LocalDateTime value = rs.getObject(column, LocalDateTime.class);
		return value == null ? null : value.toInstant(ZoneOffset.UTC).toString();
	}
}
