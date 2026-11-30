package com.santosediego.donorregistry.auth.services;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Optional;

/**
 * The first use setup code. The secret has 8 characters; the hyphen of XXXX-XXXX is for display only.
 * Not a record on purpose: the generated toString of a record would print the secret.
 */
public final class SetupCode {

	/** Letters and digits that cannot be mistaken for each other: no 0/O and no 1/I/L. */
	public static final String ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
	public static final int LENGTH = 8;

	private static final int GROUP_LENGTH = LENGTH / 2;

	// Room for the code with separators; anything longer is not even looked at
	private static final int MAX_TEXT_LENGTH = 64;

	private final String value;

	private SetupCode(String value) {
		this.value = value;
	}

	/** Empty when the text, ignoring case, hyphens and spaces, is not a well formed code. */
	public static Optional<SetupCode> parse(String text) {
		return normalize(text)
				.filter(candidate -> candidate.chars().allMatch(c -> ALPHABET.indexOf(c) >= 0))
				.map(SetupCode::new);
	}

	/**
	 * Compares ignoring case, hyphens and spaces. The comparison takes the same time however many
	 * characters are right, so the response time gives no hint about the secret (String.equals may
	 * stop at the first difference). Never throws, whatever the text.
	 */
	public boolean matches(String typed) {
		Optional<String> candidate = normalize(typed);
		// Returning early here only reveals that the format is wrong, and the format is public
		if (candidate.isEmpty()) {
			return false;
		}
		// The typed value goes first: the duration of isEqual depends only on the first argument
		return MessageDigest.isEqual(candidate.get().getBytes(StandardCharsets.US_ASCII),
				value.getBytes(StandardCharsets.US_ASCII));
	}

	/** XXXX-XXXX. Only for the startup box and the setup code file: never log it anywhere else. */
	public String formatted() {
		return value.substring(0, GROUP_LENGTH) + "-" + value.substring(GROUP_LENGTH);
	}

	// Never the value: this text may end up in logs
	@Override
	public String toString() {
		return "SetupCode[hidden]";
	}

	// The 8 characters in uppercase, without separators; empty if the text cannot be a code.
	// Only ASCII is accepted, and checked BEFORE changing the case: some other characters become
	// ASCII in uppercase (the long s becomes "S" and the ff ligature becomes "FF").
	private static Optional<String> normalize(String text) {
		if (text == null || text.length() > MAX_TEXT_LENGTH) {
			return Optional.empty();
		}
		StringBuilder result = new StringBuilder(LENGTH);
		for (int i = 0; i < text.length(); i++) {
			char c = text.charAt(i);
			if (isSeparator(c)) {
				continue;
			}
			if (!isAsciiLetterOrDigit(c)) {
				return Optional.empty();
			}
			result.append(Character.toUpperCase(c));
		}
		return result.length() == LENGTH ? Optional.of(result.toString()) : Optional.empty();
	}

	// Includes tabs, line breaks and non-breaking spaces, which come along when the code is copied
	private static boolean isSeparator(char c) {
		return c == '-' || Character.isWhitespace(c) || Character.isSpaceChar(c);
	}

	private static boolean isAsciiLetterOrDigit(char c) {
		return (c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9');
	}
}
