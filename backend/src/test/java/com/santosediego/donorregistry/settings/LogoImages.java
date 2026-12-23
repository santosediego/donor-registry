package com.santosediego.donorregistry.settings;

import java.awt.image.BufferedImage;
import java.awt.color.ColorSpace;
import java.awt.color.ICC_Profile;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.zip.CRC32;

import javax.imageio.ImageIO;

/** The images of the logo tests, all made by code: there is no image file in the repository. */
public final class LogoImages {

	private LogoImages() {
	}

	public static byte[] png(int width, int height) {
		return image("png", width, height);
	}

	public static byte[] jpeg(int width, int height) {
		return image("jpeg", width, height);
	}

	public static byte[] gif(int width, int height) {
		return image("gif", width, height);
	}

	/** A black rectangle. */
	private static byte[] image(String format, int width, int height) {
		try {
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			if (!ImageIO.write(new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB), format, out)) {
				throw new IllegalStateException("No writer for " + format);
			}
			return out.toByteArray();
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	/** A valid PNG of exactly this size: zeros after the end of the image, which readers ignore. */
	public static byte[] pngWithSize(int bytes) {
		return Arrays.copyOf(png(8, 8), bytes);
	}

	/** The first part of a file. */
	public static byte[] cut(byte[] content, int length) {
		return Arrays.copyOf(content, length);
	}

	/**
	 * Only the start of a PNG, declaring a size: the signature and the header chunk, with no pixel.
	 * A reader learns the dimensions from it without decoding anything.
	 */
	public static byte[] pngHeaderDeclaring(int width, int height) {
		try {
			ByteArrayOutputStream header = new ByteArrayOutputStream();
			DataOutputStream data = new DataOutputStream(header);
			data.writeBytes("IHDR"); // chunk type
			data.writeInt(width);
			data.writeInt(height);
			data.writeByte(8); // bits per channel
			data.writeByte(2); // color type: RGB
			data.writeByte(0); // compression: the only one that exists
			data.writeByte(0); // filter: the only one that exists
			data.writeByte(0); // not interlaced
			CRC32 crc = new CRC32();
			crc.update(header.toByteArray());

			ByteArrayOutputStream file = new ByteArrayOutputStream();
			DataOutputStream out = new DataOutputStream(file);
			out.write(new byte[] { (byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n' }); // PNG signature
			out.writeInt(13); // length of the header data, without the type
			out.write(header.toByteArray());
			out.writeInt((int) crc.getValue()); // checksum of type and data
			return file.toByteArray();
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	/**
	 * A color JPEG carrying a grayscale color profile. The two do not match, and the JDK reader
	 * throws IllegalArgumentException (not IOException) while decoding it.
	 */
	public static byte[] jpegWithGrayColorProfile() {
		byte[] jpeg = jpeg(16, 16);
		byte[] profile = ICC_Profile.getInstance(ColorSpace.CS_GRAY).getData();
		byte[] label = "ICC_PROFILE\0".getBytes(StandardCharsets.US_ASCII);
		// Segment length: these two bytes, the label, "part 1 of 1" and the profile
		int length = 2 + label.length + 2 + profile.length;
		// The segment goes right after the first one (JFIF), which starts at byte 2 and says its length
		int insertAt = 4 + ((jpeg[4] & 0xFF) << 8 | (jpeg[5] & 0xFF));

		ByteArrayOutputStream out = new ByteArrayOutputStream();
		out.write(jpeg, 0, insertAt);
		out.write(0xFF);
		out.write(0xE2); // APP2, where color profiles live
		out.write(length >> 8);
		out.write(length & 0xFF);
		out.writeBytes(label);
		out.write(1); // part number
		out.write(1); // number of parts
		out.writeBytes(profile);
		out.write(jpeg, insertAt, jpeg.length - insertAt);
		return out.toByteArray();
	}
}
