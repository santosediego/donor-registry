package com.santosediego.donorregistry.backup.services;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.zip.GZIPInputStream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import com.santosediego.donorregistry.auth.repositories.UserAccountRepository;
import com.santosediego.donorregistry.auth.services.FirstUseService;
import com.santosediego.donorregistry.auth.services.exceptions.SetupClosedException;
import com.santosediego.donorregistry.backup.dto.BackupRestoreResult;
import com.santosediego.donorregistry.backup.services.exceptions.BackupInvalidContentException;
import com.santosediego.donorregistry.backup.services.exceptions.InstallationHasDonorsException;
import com.santosediego.donorregistry.backup.services.exceptions.InvalidRestoreRequestException;

/**
 * Restores a backup on a new installation, from a PUBLIC route. The order is the security of it, and
 * nothing is read from the body before the fifth step:
 * 1. a declared size above the limit never gets here (BodySizeLimitFilter);
 * 2. there must be no administrator, and 3. the setup code must be right (the same check, the same
 * attempt counter as the rest of the first use: FirstUseService.verifyCode);
 * 4. there must be no donors; 5. only now the body is read: 2 bytes with the size of the password
 * (UTF-8), the password (at most 1 KiB), and the file, which goes to be decrypted and restored.
 * The password and the key are erased as soon as they are not needed. Only counts are logged.
 */
@Service
public class BackupRestoreService {

	private static final Logger LOG = LoggerFactory.getLogger(BackupRestoreService.class);

	static final int MAX_PASSWORD_BYTES = 1024;

	private final FirstUseService firstUse;
	private final UserAccountRepository accounts;
	private final BackupInstallation installation;
	private final BackupCipher cipher;
	private final BackupRestorer restorer;
	private final long maxUncompressedBytes;

	public BackupRestoreService(FirstUseService firstUse, UserAccountRepository accounts,
			BackupInstallation installation, BackupCipher cipher, BackupRestorer restorer, BackupLimits limits) {
		this.firstUse = firstUse;
		this.accounts = accounts;
		this.installation = installation;
		this.cipher = cipher;
		this.restorer = restorer;
		this.maxUncompressedBytes = limits.maxUncompressedBytes();
	}

	/** The body is given as something that opens it, so nothing opens it before the checks of the order above. */
	@FunctionalInterface
	public interface Body {
		InputStream open() throws IOException;
	}

	public BackupRestoreResult restore(String typedSetupCode, Body source) throws IOException {
		firstUse.verifyCode(typedSetupCode); // no administrator (404) and the right code (403, 429)
		if (installation.hasDonors()) {
			throw new InstallationHasDonorsException();
		}
		InputStream body = source.open();
		byte[] password = readPassword(body);
		byte[] content;
		try {
			byte[] file = body.readAllBytes(); // over the limit: 413 from the counting of the filter
			content = cipher.decrypt(password, file);
		} finally {
			Arrays.fill(password, (byte) 0);
		}
		BackupRestorer.Restored restored = restoreContent(content);
		firstUse.finishSetup(restored.administratorId());
		LOG.info("Backup restored (donors={}, addresses={}).", restored.donors(), restored.addresses());
		return new BackupRestoreResult(restored.donors(), restored.addresses());
	}

	// The password as NFC UTF-8, as the export made it
	private static byte[] readPassword(InputStream body) throws IOException {
		byte[] size = body.readNBytes(2);
		if (size.length < 2) {
			throw new InvalidRestoreRequestException();
		}
		int length = ((size[0] & 0xFF) << 8) | (size[1] & 0xFF);
		if (length == 0 || length > MAX_PASSWORD_BYTES) {
			throw new InvalidRestoreRequestException();
		}
		byte[] typed = body.readNBytes(length);
		try {
			if (typed.length < length) {
				throw new InvalidRestoreRequestException();
			}
			String text = StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
					.onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(typed)).toString();
			return BackupPassword.toBytes(text);
		} catch (CharacterCodingException e) {
			throw new InvalidRestoreRequestException();
		} finally {
			Arrays.fill(typed, (byte) 0);
		}
	}

	private BackupRestorer.Restored restoreContent(byte[] content) {
		try (InputStream json = new LimitedInputStream(new GZIPInputStream(new ByteArrayInputStream(content)),
				maxUncompressedBytes)) {
			return restorer.restore(json);
		} catch (IOException e) {
			throw new BackupInvalidContentException("O conteúdo do backup está corrompido ou incompleto.");
		} catch (DataIntegrityViolationException e) {
			// Two ways of creating the administrator at the same time: the database let one in, and the
			// other sees the administrator of the first, as a system already set up. The error is dropped on
			// purpose: it could quote values of the rows.
			if (accounts.count() > 0) {
				throw new SetupClosedException();
			}
			throw e;
		}
	}
}
