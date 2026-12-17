package com.santosediego.donorregistry.backup;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

import com.santosediego.donorregistry.backup.services.Argon2KeyDeriver;
import com.santosediego.donorregistry.backup.services.BackupCipher;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Makes and opens backup files in the tests, so a test can change what is inside (a donor with a bad
 * CPF, a wrong count) and seal it again with the real envelope. All data is fictitious.
 */
final class BackupFiles {

	static final JsonMapper MAPPER = JsonMapper.builder().build();
	private static final BackupCipher CIPHER = new BackupCipher(new Argon2KeyDeriver(), new SecureRandom());

	private BackupFiles() {
	}

	/** The body of POST /setup/restore: 2 bytes with the size of the password, the password, the file. */
	static byte[] frame(String password, byte[] file) {
		byte[] typed = password.getBytes(StandardCharsets.UTF_8);
		return ByteBuffer.allocate(2 + typed.length + file.length).putShort((short) typed.length).put(typed).put(file)
				.array();
	}

	static ObjectNode open(byte[] file, String password) {
		try (GZIPInputStream in = new GZIPInputStream(
				new ByteArrayInputStream(CIPHER.decrypt(password.getBytes(StandardCharsets.UTF_8), file)))) {
			return (ObjectNode) MAPPER.readTree(in.readAllBytes());
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	static byte[] seal(JsonNode content, String password) {
		return seal(MAPPER.writeValueAsBytes(content), password);
	}

	static byte[] seal(byte[] json, String password) {
		ByteArrayOutputStream file = new ByteArrayOutputStream();
		try (OutputStream out = new GZIPOutputStream(
				CIPHER.encrypt(password.getBytes(StandardCharsets.UTF_8), file))) {
			out.write(json);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		return file.toByteArray();
	}

	/** The donors of the file replaced by this many, with these CPFs; counts follow. */
	static ObjectNode withDonors(ObjectNode content, java.util.List<String> cpfs) {
		ArrayNode donors = content.putArray("donors");
		for (String cpf : cpfs) {
			ObjectNode donor = donors.addObject();
			donor.put("name", "Doador Ficticio " + cpf);
			donor.put("cpf", cpf);
			donor.putNull("rg");
			donor.put("birthDate", "1990-01-01");
			donor.put("gender", "M");
			donor.putNull("maritalStatus");
			donor.putNull("bloodType");
			donor.put("phone", "31999990000");
			donor.putNull("weight");
			donor.put("createdAt", "2024-01-01T00:00:00Z");
			donor.putNull("updatedAt");
			donor.putNull("address");
		}
		ObjectNode counts = (ObjectNode) content.get("counts");
		counts.put("donors", cpfs.size());
		counts.put("addresses", 0);
		return content;
	}

	/** The smallest valid content: an administrator, empty settings, no logo, no donors. */
	static ObjectNode minimalContent(String username, String passwordHash) {
		return minimalContent(username, passwordHash, 0);
	}

	/**
	 * The same, with a logo of this many random bytes (they do not compress): a way to make a file larger
	 * than the global limit of 64 KiB while it is still far below the limit of the restoration.
	 */
	static ObjectNode minimalContent(String username, String passwordHash, int logoBytes) {
		ObjectNode content = MAPPER.createObjectNode();
		content.put("format", "donor-registry-backup");
		content.put("formatVersion", 1);
		content.put("createdAt", "2024-01-01T00:00:00Z");
		ObjectNode administrator = content.putObject("administrator");
		administrator.put("username", username);
		administrator.put("passwordHash", passwordHash);
		administrator.put("recoveryCodeHash", passwordHash);
		administrator.put("createdAt", "2024-01-01T00:00:00Z");
		administrator.putNull("updatedAt");
		ObjectNode settings = content.putObject("settings");
		settings.putNull("name").putNull("phone").putNull("email");
		settings.put("createdAt", "2024-01-01T00:00:00Z");
		settings.putNull("updatedAt");
		if (logoBytes == 0) {
			content.putNull("logo");
		} else {
			byte[] random = new byte[logoBytes];
			new SecureRandom().nextBytes(random);
			ObjectNode logo = content.putObject("logo");
			logo.put("contentType", "image/png");
			logo.put("content", java.util.Base64.getEncoder().encodeToString(random));
			logo.put("createdAt", "2024-01-01T00:00:00Z");
			logo.putNull("updatedAt");
		}
		content.putArray("donors");
		ObjectNode counts = content.putObject("counts");
		counts.put("donors", 0).put("addresses", 0).put("logo", logoBytes == 0 ? 0 : 1);
		return content;
	}
}
