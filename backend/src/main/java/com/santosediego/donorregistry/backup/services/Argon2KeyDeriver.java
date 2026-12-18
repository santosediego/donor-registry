package com.santosediego.donorregistry.backup.services;

import java.time.Duration;
import java.util.concurrent.Semaphore;

import org.bouncycastle.crypto.generators.Argon2BytesGenerator;
import org.bouncycastle.crypto.params.Argon2Parameters;

import com.santosediego.donorregistry.backup.services.exceptions.BackupBusyException;

/**
 * Argon2id with the parameters of the header (already checked by BackupHeader.parse). Each derivation
 * uses up to 128 MiB of heap, so only one runs at a time: another caller does not wait, it is sent
 * away with a time to try again.
 */
public class Argon2KeyDeriver implements KeyDeriver {

	public static final int KEY_BYTES = 32;
	private static final Duration RETRY_AFTER = Duration.ofSeconds(5);

	private final Semaphore turn = new Semaphore(1);

	@Override
	public byte[] derive(byte[] password, BackupHeader header) {
		if (!turn.tryAcquire()) {
			throw new BackupBusyException(RETRY_AFTER);
		}
		try {
			Argon2Parameters parameters = new Argon2Parameters.Builder(Argon2Parameters.ARGON2_id)
					.withVersion(Argon2Parameters.ARGON2_VERSION_13)
					.withSalt(header.salt())
					.withMemoryAsKB((int) header.memoryKiB())
					.withIterations(header.iterations())
					.withParallelism(header.parallelism())
					.build();
			Argon2BytesGenerator generator = new Argon2BytesGenerator();
			generator.init(parameters);
			byte[] key = new byte[KEY_BYTES];
			generator.generateBytes(password, key);
			return key;
		} finally {
			turn.release();
		}
	}
}
