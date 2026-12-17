package com.santosediego.donorregistry.backup.services;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.zip.GZIPOutputStream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.santosediego.donorregistry.auth.services.validation.PasswordPolicy;
import com.santosediego.donorregistry.backup.services.exceptions.BackupPasswordException;
import com.santosediego.donorregistry.backup.services.exceptions.BackupPasswordException.FieldError;
import com.santosediego.donorregistry.backup.services.exceptions.BackupTooLargeException;

import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.json.JsonMapper;

/**
 * Makes the backup file in memory (nothing goes to disk): JSON, gzip, then the envelope. The password
 * and the key are erased as soon as they are not needed. Only counts and sizes go to the log.
 */
@Service
public class BackupExportService {

	private static final Logger LOG = LoggerFactory.getLogger(BackupExportService.class);

	private final BackupCipher cipher;
	private final BackupSnapshot snapshot;
	private final JsonMapper mapper;
	private final long maxFileBytes;

	public BackupExportService(BackupCipher cipher, BackupSnapshot snapshot, BackupJson json, BackupLimits limits) {
		this.cipher = cipher;
		this.snapshot = snapshot;
		this.mapper = json.mapper();
		this.maxFileBytes = limits.maxFileBytes();
	}

	/** The whole encrypted file. */
	public byte[] export(String password, String confirmation) {
		requireAcceptedPassword(password, confirmation);
		byte[] passwordBytes = BackupPassword.toBytes(password);
		try {
			ByteArrayOutputStream file = new ByteArrayOutputStream();
			BackupSnapshot.Written written;
			try (JsonGenerator out = mapper.createGenerator(new GZIPOutputStream(
					cipher.encrypt(passwordBytes, new LimitedOutputStream(file, maxFileBytes))))) {
				written = snapshot.write(out);
			}
			LOG.info("Backup exported (donors={}, addresses={}, bytes={}).", written.donors(), written.addresses(),
					file.size());
			return file.toByteArray();
		} catch (IOException e) {
			throw new UncheckedIOException("The backup could not be written.", e);
		} finally {
			Arrays.fill(passwordBytes, (byte) 0);
		}
	}

	// The policy of the administrator password: the file can be attacked offline for as long as it exists
	private static void requireAcceptedPassword(String password, String confirmation) {
		List<FieldError> errors = new ArrayList<>();
		PasswordPolicy.validate(password, null).forEach(message -> errors.add(new FieldError("password", message)));
		if (password == null || confirmation == null || !BackupPassword.same(password, confirmation)) {
			errors.add(new FieldError("confirmation", "A confirmação da senha não confere."));
		}
		if (!errors.isEmpty()) {
			throw new BackupPasswordException(errors);
		}
	}

	/** Fails with BackupTooLargeException once more than the limit is written. */
	private static final class LimitedOutputStream extends OutputStream {

		private final OutputStream target;
		private final long limit;
		private long written;

		LimitedOutputStream(OutputStream target, long limit) {
			this.target = target;
			this.limit = limit;
		}

		private void count(long bytes) {
			written += bytes;
			if (written > limit) {
				throw new BackupTooLargeException();
			}
		}

		@Override
		public void write(int b) throws IOException {
			count(1);
			target.write(b);
		}

		@Override
		public void write(byte[] bytes, int offset, int length) throws IOException {
			count(length);
			target.write(bytes, offset, length);
		}
	}
}
