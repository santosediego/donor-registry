package com.santosediego.donorregistry.backup.services;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.Arrays;

/**
 * The password of the backup as the bytes the key derivation takes: NFC, then UTF-8. The same characters
 * can arrive as different code points ("é" as one, or "e" plus an accent), and a backup made with one
 * form must be restored with the other. The only place where this is done, for the export and the restoration.
 */
final class BackupPassword {

	private BackupPassword() {
	}

	static byte[] toBytes(String password) {
		ByteBuffer encoded = StandardCharsets.UTF_8.encode(Normalizer.normalize(password, Normalizer.Form.NFC));
		byte[] bytes = new byte[encoded.remaining()];
		encoded.get(bytes);
		if (encoded.hasArray()) {
			Arrays.fill(encoded.array(), (byte) 0);
		}
		return bytes;
	}

	/** The same password, whatever the form of its characters. */
	static boolean same(String first, String second) {
		return Normalizer.normalize(first, Normalizer.Form.NFC).equals(Normalizer.normalize(second, Normalizer.Form.NFC));
	}
}
