package com.santosediego.donorregistry.backup;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.santosediego.donorregistry.backup.services.Argon2KeyDeriver;
import com.santosediego.donorregistry.backup.services.BackupCipher;
import com.santosediego.donorregistry.backup.services.BackupHeader;
import com.santosediego.donorregistry.backup.services.KeyDeriver;
import com.santosediego.donorregistry.backup.services.exceptions.BackupDecryptionException;
import com.santosediego.donorregistry.backup.services.exceptions.BackupVersionTooNewException;
import com.santosediego.donorregistry.backup.services.exceptions.NotABackupException;

/** The envelope alone: no Spring, no database. Passwords and contents are made up. */
class BackupCryptoTest {

	private static final byte[] PASSWORD = "senha-de-teste-do-backup".getBytes(StandardCharsets.UTF_8);
	private static final byte[] CONTENT = "conteudo ficticio do backup".getBytes(StandardCharsets.UTF_8);

	// Offsets in the header (see BackupHeader)
	private static final int VERSION_AT = 8;
	private static final int KDF_AT = 11;
	private static final int MEMORY_AT = 12;
	private static final int ITERATIONS_AT = 16;
	private static final int PARALLELISM_AT = 17;

	/** Does not derive anything: counts the calls, so a test can prove none happened. */
	private static final class CountingDeriver implements KeyDeriver {

		final AtomicInteger calls = new AtomicInteger();

		@Override
		public byte[] derive(byte[] password, BackupHeader header) {
			calls.incrementAndGet();
			byte[] key = new byte[32];
			Arrays.fill(key, (byte) 7);
			return key;
		}
	}

	private static byte[] encrypt(BackupCipher cipher, byte[] password, byte[] content) throws IOException {
		ByteArrayOutputStream file = new ByteArrayOutputStream();
		try (OutputStream out = cipher.encrypt(password, file)) {
			out.write(content);
		}
		return file.toByteArray();
	}

	private static BackupCipher realCipher() {
		return new BackupCipher(new Argon2KeyDeriver(), new SecureRandom());
	}

	@Test
	@DisplayName("B-1: Dado um conteúdo cifrado com a senha, quando decifra com a mesma senha, então volta idêntico")
	void decryptsWhatWasEncrypted() throws IOException {
		// Arrange
		BackupCipher cipher = realCipher();
		byte[] file = encrypt(cipher, PASSWORD, CONTENT);

		// Act
		byte[] content = cipher.decrypt(PASSWORD, file);

		// Assert
		assertThat(content).isEqualTo(CONTENT);
		assertThat(file).hasSize(BackupHeader.SIZE + CONTENT.length + BackupHeader.TAG_BYTES);
	}

	@Test
	@DisplayName("B-3: Dado um arquivo cifrado, quando decifra com outra senha, então falha com a mesma exceção de arquivo alterado")
	void wrongPasswordFailsCleanly() throws IOException {
		// Arrange
		BackupCipher cipher = realCipher();
		byte[] file = encrypt(cipher, PASSWORD, CONTENT);

		// Act and Assert
		assertThatThrownBy(() -> cipher.decrypt("outra-senha-qualquer".getBytes(StandardCharsets.UTF_8), file))
				.isInstanceOf(BackupDecryptionException.class);
	}

	@ParameterizedTest(name = "{0}")
	@CsvSource({ "flags (só a AAD protege este byte),10", "corpo,50", "último byte (a tag),-1" })
	@DisplayName("B-3: Dado um arquivo com um byte alterado, quando decifra, então falha")
	void anyAlteredByteFails(String where, int position) throws IOException {
		// Arrange
		BackupCipher cipher = realCipher();
		byte[] file = encrypt(cipher, PASSWORD, CONTENT);
		int index = position < 0 ? file.length + position : position;
		file[index] ^= 0x01;

		// Act and Assert
		assertThatThrownBy(() -> cipher.decrypt(PASSWORD, file)).isInstanceOf(BackupDecryptionException.class);
	}

	@ParameterizedTest(name = "{0}")
	@CsvSource({ "cortado no cabeçalho,NOT_A_BACKUP", "texto qualquer,NOT_A_BACKUP", "cortado no fim do corpo,ALTERED" })
	@DisplayName("B-3: Dado um arquivo truncado ou que não é um backup, quando decifra, então falha")
	void truncatedAndForeignFilesFail(String description, String expected) throws IOException {
		// Arrange
		BackupCipher cipher = realCipher();
		byte[] file = encrypt(cipher, PASSWORD, CONTENT);
		byte[] given = switch (expected) {
		case "ALTERED" -> Arrays.copyOf(file, file.length - 5);
		default -> description.startsWith("texto")
				? "isto nao e um backup, e so um texto comprido o bastante para ter o tamanho de um cabecalho"
						.getBytes(StandardCharsets.UTF_8)
				: Arrays.copyOf(file, 20);
		};

		// Act and Assert
		Class<? extends RuntimeException> type = expected.equals("ALTERED") ? BackupDecryptionException.class
				: NotABackupException.class;
		assertThatThrownBy(() -> cipher.decrypt(PASSWORD, given)).isInstanceOf(type);
	}

	@Test
	@DisplayName("B-4: Dado um arquivo de versão mais nova, quando decifra, então recusa sem derivar a chave")
	void newerVersionIsRefusedBeforeDerivingTheKey() throws IOException {
		// Arrange
		CountingDeriver deriver = new CountingDeriver();
		BackupCipher cipher = new BackupCipher(deriver, new SecureRandom());
		byte[] file = encrypt(cipher, PASSWORD, CONTENT);
		int afterEncrypt = deriver.calls.get();
		ByteBuffer.wrap(file).putShort(VERSION_AT, (short) (BackupHeader.CURRENT_VERSION + 1));

		// Act and Assert
		assertThatThrownBy(() -> cipher.decrypt(PASSWORD, file)).isInstanceOf(BackupVersionTooNewException.class);
		assertThat(deriver.calls.get()).as("keys derived to read the file").isEqualTo(afterEncrypt);
	}

	@ParameterizedTest(name = "{0}")
	@CsvSource({ "memória de 2 TiB", "memória abaixo do mínimo", "iterações demais", "zero iterações", "paralelismo zero",
			"KDF desconhecido" })
	@DisplayName("B-4: Dado parâmetros do Argon2 fora dos limites, quando decifra, então recusa sem derivar a chave")
	void forgedArgon2ParametersAreRefusedBeforeDerivingTheKey(String description) throws IOException {
		// Arrange
		CountingDeriver deriver = new CountingDeriver();
		BackupCipher cipher = new BackupCipher(deriver, new SecureRandom());
		byte[] file = encrypt(cipher, PASSWORD, CONTENT);
		int afterEncrypt = deriver.calls.get();
		switch (description) {
		case "memória de 2 TiB" -> ByteBuffer.wrap(file).putInt(MEMORY_AT, Integer.MIN_VALUE + 1); // 2^31 KiB as unsigned
		case "memória abaixo do mínimo" -> ByteBuffer.wrap(file).putInt(MEMORY_AT, 8);
		case "iterações demais" -> file[ITERATIONS_AT] = (byte) 200;
		case "zero iterações" -> file[ITERATIONS_AT] = 0;
		case "paralelismo zero" -> file[PARALLELISM_AT] = 0;
		case "KDF desconhecido" -> file[KDF_AT] = 2;
		default -> throw new IllegalArgumentException(description);
		}

		// Act and Assert
		assertThatThrownBy(() -> cipher.decrypt(PASSWORD, file)).isInstanceOf(NotABackupException.class);
		assertThat(deriver.calls.get()).as("keys derived to read the file").isEqualTo(afterEncrypt);
	}

	@Test
	@DisplayName("B-3: Dado dois arquivos feitos com a mesma senha e o mesmo conteúdo, quando compara, então sal, nonce e bytes diferem")
	void saltAndNonceAreNewEveryTime() throws IOException {
		// Arrange
		BackupCipher cipher = new BackupCipher(new CountingDeriver(), new SecureRandom());

		// Act
		BackupHeader first = BackupHeader.parse(encrypt(cipher, PASSWORD, CONTENT));
		BackupHeader second = BackupHeader.parse(encrypt(cipher, PASSWORD, CONTENT));

		// Assert
		assertThat(first.nonce()).isNotEqualTo(second.nonce());
		assertThat(first.salt()).isNotEqualTo(second.salt());
	}
}
