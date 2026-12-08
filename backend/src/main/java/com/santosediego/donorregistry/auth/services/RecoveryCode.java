package com.santosediego.donorregistry.auth.services;

import java.util.Optional;

/**
 * The administrator's recovery code: 16 characters of Crockford's Base32 (80 bits), shown as
 * XXXX-XXXX-XXXX-XXXX. The hyphens are for display only. Only its hash is stored (PasswordHasher);
 * it is never compared as text. Not a record on purpose: the generated toString would print the secret.
 * Not to be confused with the setup code (SetupCode), which belongs to the installation.
 */
public final class RecoveryCode {

	/** Crockford's Base32: no I, L, O or U. */
	public static final String ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ";
	public static final int LENGTH = 16;

	private static final int GROUP_LENGTH = 4;

	// Room for the code with separators; anything longer is not even looked at
	private static final int MAX_TEXT_LENGTH = 64;

	private final String value;

	private RecoveryCode(String value) {
		this.value = value;
	}

	/**
	 * Empty when the text is not a well formed code. Ignores case, hyphens and spaces, and reads O as
	 * 0 and I or L as 1. Any other character outside the alphabet (U, an accent, a symbol) makes it
	 * impossible: nothing is silently dropped or converted.
	 */
	public static Optional<RecoveryCode> parse(String text) {
		if (text == null || text.length() > MAX_TEXT_LENGTH) {
			return Optional.empty();
		}
		StringBuilder result = new StringBuilder(LENGTH);
		for (int i = 0; i < text.length(); i++) {
			char c = text.charAt(i);
			if (isSeparator(c)) {
				continue;
			}
			// ASCII is checked BEFORE changing the case: some other characters become ASCII in
			// uppercase (the long s becomes "S" and the ff ligature becomes "FF")
			if (!isAsciiLetterOrDigit(c)) {
				return Optional.empty();
			}
			char symbol = readAlike(Character.toUpperCase(c));
			if (ALPHABET.indexOf(symbol) < 0) {
				return Optional.empty();
			}
			result.append(symbol);
		}
		return result.length() == LENGTH ? Optional.of(new RecoveryCode(result.toString())) : Optional.empty();
	}

	/** XXXX-XXXX-XXXX-XXXX. Only for the one response that hands the code over: never log it. */
	public String formatted() {
		StringBuilder text = new StringBuilder(LENGTH + LENGTH / GROUP_LENGTH - 1);
		for (int i = 0; i < LENGTH; i += GROUP_LENGTH) {
			if (i > 0) {
				text.append('-');
			}
			text.append(value, i, i + GROUP_LENGTH);
		}
		return text.toString();
	}

	/** The 16 normalized characters: what is hashed and verified. Only for this package. */
	String secret() {
		return value;
	}

	// Never the value: this text may end up in logs
	@Override
	public String toString() {
		return "RecoveryCode[hidden]";
	}

	// The letters Crockford reads as digits, because they are easily mistaken for them
	private static char readAlike(char c) {
		return switch (c) {
		case 'O' -> '0';
		case 'I', 'L' -> '1';
		default -> c;
		};
	}

	// Includes tabs, line breaks and non-breaking spaces, which come along when the code is copied
	private static boolean isSeparator(char c) {
		return c == '-' || Character.isWhitespace(c) || Character.isSpaceChar(c);
	}

	private static boolean isAsciiLetterOrDigit(char c) {
		return (c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9');
	}
}
