package com.santosediego.donorregistry.settings.services.validation;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageInputStream;

import org.springframework.stereotype.Component;

import com.santosediego.donorregistry.settings.services.exceptions.InvalidLogoException;
import com.santosediego.donorregistry.settings.services.exceptions.LogoTooLargeException;

/**
 * Decides whether some bytes may be stored as the logo. Only the bytes count: the file name and the
 * type declared by the client are never received here. It does not depend on the upload, so a logo
 * that comes from somewhere else (a restored backup) goes through the same rules.
 */
@Component
public class LogoImageValidator {

	/** 1 MiB. The multipart limit in application.properties is the first barrier; this is the rule. */
	static final int MAX_BYTES = 1_048_576;

	static final int MAX_SIDE = 2000;

	private static final String EMPTY = "O arquivo está vazio.";
	private static final String WRONG_FORMAT = "O logo deve ser uma imagem PNG ou JPG.";
	private static final String TOO_MANY_PIXELS = "O logo deve ter no máximo " + MAX_SIDE
			+ " pixels de largura e de altura.";
	private static final String UNREADABLE = "Não foi possível ler a imagem. "
			+ "Salve-a de novo como PNG ou JPEG comum (RGB).";

	// The first bytes every file of the format has
	private static final byte[] PNG_START = { (byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n' };
	private static final byte[] JPEG_START = { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF };

	private enum Format {
		PNG("png", "image/png"),
		JPEG("jpeg", "image/jpeg");

		private final String readerName;
		private final String contentType;

		Format(String readerName, String contentType) {
			this.readerName = readerName;
			this.contentType = contentType;
		}
	}

	/** Returns the content type found in the bytes, or throws if they are not an acceptable logo. */
	public String validate(byte[] content) {
		if (content.length == 0) {
			throw new InvalidLogoException(EMPTY);
		}
		if (content.length > MAX_BYTES) {
			throw new LogoTooLargeException();
		}
		Format format = formatOf(content);
		decode(content, format);
		return format.contentType;
	}

	private static Format formatOf(byte[] content) {
		if (startsWith(content, PNG_START)) {
			return Format.PNG;
		}
		if (startsWith(content, JPEG_START)) {
			return Format.JPEG;
		}
		throw new InvalidLogoException(WRONG_FORMAT);
	}

	private static boolean startsWith(byte[] content, byte[] start) {
		return content.length >= start.length && Arrays.equals(content, 0, start.length, start, 0, start.length);
	}

	/**
	 * Reads the size from the header first: a tiny file may declare a huge image, and decoding it
	 * would take all the memory. Only then decodes everything, to be sure it is a real image.
	 */
	private static void decode(byte[] content, Format format) {
		ImageReader reader = ImageIO.getImageReadersByFormatName(format.readerName).next();
		// In memory on purpose: ImageIO.createImageInputStream would cache it in a temporary file
		try (ImageInputStream input = new MemoryCacheImageInputStream(new ByteArrayInputStream(content))) {
			// true, true: read forward only and skip the metadata
			reader.setInput(input, true, true);
			AtomicBoolean warned = new AtomicBoolean();
			reader.addIIOReadWarningListener((source, warning) -> warned.set(true));
			if (reader.getWidth(0) > MAX_SIDE || reader.getHeight(0) > MAX_SIDE) {
				throw new InvalidLogoException(TOO_MANY_PIXELS);
			}
			reader.read(0);
			// A truncated JPEG does not fail: the reader fills the missing part and only warns
			if (format == Format.JPEG && warned.get()) {
				throw new InvalidLogoException(UNREADABLE);
			}
		} catch (InvalidLogoException e) {
			throw e;
		} catch (IOException | RuntimeException e) {
			// RuntimeException too: the readers throw several of them on malformed files
			throw new InvalidLogoException(UNREADABLE);
		} finally {
			reader.dispose();
		}
	}
}
