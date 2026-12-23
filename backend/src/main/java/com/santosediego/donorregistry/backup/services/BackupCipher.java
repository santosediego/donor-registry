package com.santosediego.donorregistry.backup.services;

import java.io.IOException;
import java.io.OutputStream;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.CipherOutputStream;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import com.santosediego.donorregistry.backup.services.exceptions.BackupDecryptionException;

/**
 * The envelope: header + AES-256-GCM(content). The key comes from the password by Argon2id with a new
 * random salt for every file, and the nonce is new and random too, so a key and a nonce never meet twice.
 * The whole header goes to the GCM as associated data (AAD): it is not secret, but a change in any byte
 * of it (the version, the reserved flags) makes the tag fail instead of going unnoticed. Only what the
 * platform offers is used (AES-GCM); the one thing this class adds is the order of the steps.
 *
 * The password and key arrays are erased by the caller or here as soon as they are no longer needed.
 * A String copy of the password, made by whoever typed it, cannot be erased: a known limit.
 */
public class BackupCipher {

	private static final String TRANSFORMATION = "AES/GCM/NoPadding";
	private static final int TAG_BITS = BackupHeader.TAG_BYTES * 8;

	private final KeyDeriver deriver;
	private final SecureRandom random;

	public BackupCipher(KeyDeriver deriver, SecureRandom random) {
		this.deriver = deriver;
		this.random = random;
	}

	/**
	 * Writes the header to sink and returns the stream that encrypts what is written to it. Closing the
	 * returned stream writes the GCM tag and closes sink.
	 */
	public OutputStream encrypt(byte[] password, OutputStream sink) throws IOException {
		byte[] salt = new byte[BackupHeader.SALT_BYTES];
		byte[] nonce = new byte[BackupHeader.NONCE_BYTES];
		random.nextBytes(salt);
		random.nextBytes(nonce);
		BackupHeader header = new BackupHeader(BackupHeader.CURRENT_VERSION, 0, BackupHeader.KDF_ARGON2ID,
				BackupHeader.DEFAULT_MEMORY_KIB, BackupHeader.DEFAULT_ITERATIONS, BackupHeader.DEFAULT_PARALLELISM,
				salt, nonce);
		byte[] encoded = header.encode();
		Cipher cipher = newCipher(Cipher.ENCRYPT_MODE, password, header, encoded);
		sink.write(encoded);
		return new CipherOutputStream(sink, cipher);
	}

	/**
	 * The content of a whole file. The header is read and checked first (not a backup, newer version,
	 * parameters out of the limits: all before any key is derived). Wrong password and altered file are
	 * the same failure: the GCM cannot tell them apart.
	 */
	public byte[] decrypt(byte[] password, byte[] file) {
		BackupHeader header = BackupHeader.parse(file);
		byte[] encoded = Arrays.copyOfRange(file, 0, BackupHeader.SIZE);
		Cipher cipher = newCipher(Cipher.DECRYPT_MODE, password, header, encoded);
		try {
			return cipher.doFinal(file, BackupHeader.SIZE, file.length - BackupHeader.SIZE);
		} catch (GeneralSecurityException e) {
			throw new BackupDecryptionException();
		}
	}

	private Cipher newCipher(int mode, byte[] password, BackupHeader header, byte[] associatedData) {
		byte[] key = deriver.derive(password, header);
		try {
			Cipher cipher = Cipher.getInstance(TRANSFORMATION);
			cipher.init(mode, new SecretKeySpec(key, "AES"), new GCMParameterSpec(TAG_BITS, header.nonce()));
			cipher.updateAAD(associatedData);
			return cipher;
		} catch (GeneralSecurityException e) {
			// Not the caller's fault and nothing to say about the password: a broken platform
			throw new IllegalStateException("AES-GCM is not available.", e);
		} finally {
			Arrays.fill(key, (byte) 0);
		}
	}
}
