package com.santosediego.donorregistry.backup.services;

import java.nio.ByteBuffer;
import java.util.Arrays;

import com.santosediego.donorregistry.backup.services.exceptions.BackupVersionTooNewException;
import com.santosediego.donorregistry.backup.services.exceptions.NotABackupException;

/**
 * The fixed header of a backup file (46 bytes, big-endian). All of it is authenticated by the GCM
 * (see BackupCipher), so changing any byte of it makes the file fail. The Argon2 parameters come from
 * whoever sent the file: parse() checks them against fixed limits, and nothing derives a key before that.
 *
 * <pre>
 * magic "DRBACKUP" (8) | formatVersion u16 | flags u8 (reserved, 0) | kdfId u8 (1 = Argon2id v1.3)
 * | memoryKiB u32 | iterations u8 | parallelism u8 | salt (16) | nonce (12)
 * </pre>
 */
public record BackupHeader(int version, int flags, int kdfId, long memoryKiB, int iterations, int parallelism,
		byte[] salt, byte[] nonce) {

	private static final byte[] MAGIC = { 'D', 'R', 'B', 'A', 'C', 'K', 'U', 'P' };

	public static final int SIZE = 46;
	public static final int SALT_BYTES = 16;
	public static final int NONCE_BYTES = 12;
	public static final int TAG_BYTES = 16;

	/** The newest format this application reads and writes. */
	public static final int CURRENT_VERSION = 1;
	public static final int KDF_ARGON2ID = 1;

	// What a file may ask of this server. Written files use the DEFAULT_* values (RFC 9106, second recommendation)
	public static final int DEFAULT_MEMORY_KIB = 65_536;
	public static final int DEFAULT_ITERATIONS = 3;
	public static final int DEFAULT_PARALLELISM = 4;
	public static final long MIN_MEMORY_KIB = 19_456;
	public static final long MAX_MEMORY_KIB = 131_072;
	public static final int MIN_ITERATIONS = 2;
	public static final int MAX_ITERATIONS = 10;
	public static final int MAX_PARALLELISM = 8;

	public byte[] encode() {
		return ByteBuffer.allocate(SIZE).put(MAGIC).putShort((short) version).put((byte) flags).put((byte) kdfId)
				.putInt((int) memoryKiB).put((byte) iterations).put((byte) parallelism).put(salt).put(nonce).array();
	}

	/**
	 * Reads and checks the header of a whole file. A file with no room for the header and the GCM tag, or
	 * without the magic, is not a backup. The version is checked before the parameters: a newer format
	 * may use other ones.
	 */
	public static BackupHeader parse(byte[] file) {
		if (file.length < SIZE + TAG_BYTES || !Arrays.equals(file, 0, MAGIC.length, MAGIC, 0, MAGIC.length)) {
			throw new NotABackupException();
		}
		ByteBuffer in = ByteBuffer.wrap(file, MAGIC.length, SIZE - MAGIC.length);
		int version = in.getShort() & 0xFFFF;
		int flags = in.get() & 0xFF;
		int kdfId = in.get() & 0xFF;
		long memoryKiB = in.getInt() & 0xFFFFFFFFL;
		int iterations = in.get() & 0xFF;
		int parallelism = in.get() & 0xFF;
		byte[] salt = new byte[SALT_BYTES];
		in.get(salt);
		byte[] nonce = new byte[NONCE_BYTES];
		in.get(nonce);
		if (version > CURRENT_VERSION) {
			throw new BackupVersionTooNewException();
		}
		boolean acceptable = version >= 1 && kdfId == KDF_ARGON2ID && memoryKiB >= MIN_MEMORY_KIB
				&& memoryKiB <= MAX_MEMORY_KIB && iterations >= MIN_ITERATIONS && iterations <= MAX_ITERATIONS
				&& parallelism >= 1 && parallelism <= MAX_PARALLELISM;
		if (!acceptable) {
			throw new NotABackupException();
		}
		return new BackupHeader(version, flags, kdfId, memoryKiB, iterations, parallelism, salt, nonce);
	}

	// A record prints every field: nothing of a header (salt, nonce) is worth a log line
	@Override
	public String toString() {
		return "BackupHeader[version=" + version + "]";
	}
}
