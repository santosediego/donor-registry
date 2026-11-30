package com.santosediego.donorregistry.auth.services;

import static java.nio.file.StandardCopyOption.ATOMIC_MOVE;
import static java.nio.file.StandardCopyOption.REPLACE_EXISTING;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.attribute.FileAttribute;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Optional;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.santosediego.donorregistry.auth.services.exceptions.SetupCodeStorageException;

/**
 * setup-code.txt, in the data directory: the code and a line break, nothing else, readable by the
 * owner only. Nothing read from it is ever logged or put in an exception.
 */
public class SetupCodeFile {

	public static final String FILE_NAME = "setup-code.txt";

	private static final Logger LOG = LoggerFactory.getLogger(SetupCodeFile.class);

	private static final String TEMP_PREFIX = "setup-code";
	private static final String TEMP_SUFFIX = ".tmp";

	// A valid file has about 10 bytes; a bigger one is not even read whole
	private static final int MAX_BYTES = 64;

	private static final Set<PosixFilePermission> FILE_PERMISSIONS = PosixFilePermissions.fromString("rw-------");
	private static final Set<PosixFilePermission> DIRECTORY_PERMISSIONS = PosixFilePermissions.fromString("rwx------");

	private final Path directory;
	private final Path file;

	public SetupCodeFile(Path directory) {
		this.directory = directory;
		this.file = directory.resolve(FILE_NAME);
	}

	public Path path() {
		return file;
	}

	/** Empty when there is no file, and also when its content is not a code. */
	public Optional<SetupCode> read() {
		byte[] content;
		try (InputStream input = Files.newInputStream(file)) {
			content = input.readNBytes(MAX_BYTES + 1);
		} catch (NoSuchFileException e) {
			return Optional.empty();
		} catch (IOException e) {
			throw new SetupCodeStorageException(file, e);
		}
		Optional<SetupCode> code = content.length > MAX_BYTES ? Optional.empty()
				: SetupCode.parse(new String(content, StandardCharsets.US_ASCII));
		if (code.isEmpty()) {
			LOG.warn("Invalid content in {}; it will be replaced by a new setup code.", file.toAbsolutePath());
		}
		return code;
	}

	/**
	 * Writes to a temporary file and renames it over the real one (atomic): whoever reads sees the
	 * old file or the new one, never half of it.
	 */
	public void write(SetupCode code) {
		try {
			createDirectory();
			Path temporary = Files.createTempFile(directory, TEMP_PREFIX, TEMP_SUFFIX, ownerOnly(FILE_PERMISSIONS));
			try {
				Files.writeString(temporary, code.formatted() + "\n", StandardCharsets.US_ASCII);
				Files.move(temporary, file, ATOMIC_MOVE, REPLACE_EXISTING);
			} finally {
				Files.deleteIfExists(temporary); // only still there if something failed
			}
		} catch (IOException e) {
			throw new SetupCodeStorageException(file, e);
		}
		if (!supportsPosixPermissions()) {
			LOG.warn("Cannot restrict the permissions of {} on this system; protect the data directory.",
					file.toAbsolutePath());
		}
	}

	/** For a file that is reused: someone may have opened its permissions since it was written. */
	public void restrictToOwner() {
		if (!supportsPosixPermissions()) {
			LOG.warn("Cannot restrict the permissions of {} on this system; protect the data directory.",
					file.toAbsolutePath());
			return;
		}
		try {
			Files.setPosixFilePermissions(file, FILE_PERMISSIONS);
		} catch (IOException e) {
			throw new SetupCodeStorageException(file, e);
		}
	}

	/** Deletes the file and any temporary file left by an interrupted write. Fine if there is none. */
	public void delete() {
		try {
			Files.deleteIfExists(file);
			deleteTemporaryFiles();
		} catch (IOException e) {
			throw new SetupCodeStorageException(file, e);
		}
	}

	private void deleteTemporaryFiles() throws IOException {
		if (!Files.isDirectory(directory)) {
			return;
		}
		try (DirectoryStream<Path> leftovers = Files.newDirectoryStream(directory,
				TEMP_PREFIX + "*" + TEMP_SUFFIX)) {
			for (Path leftover : leftovers) {
				Files.deleteIfExists(leftover);
			}
		}
	}

	// An existing directory keeps the permissions its owner gave it
	private void createDirectory() throws IOException {
		if (!Files.isDirectory(directory)) {
			Files.createDirectories(directory, ownerOnly(DIRECTORY_PERMISSIONS));
		}
	}

	// Permissions given at creation: the file never exists, not even for an instant, open to others
	private FileAttribute<?>[] ownerOnly(Set<PosixFilePermission> permissions) {
		return supportsPosixPermissions()
				? new FileAttribute<?>[] { PosixFilePermissions.asFileAttribute(permissions) }
				: new FileAttribute<?>[0];
	}

	// False on Windows, for example
	private boolean supportsPosixPermissions() {
		return directory.getFileSystem().supportedFileAttributeViews().contains("posix");
	}
}
