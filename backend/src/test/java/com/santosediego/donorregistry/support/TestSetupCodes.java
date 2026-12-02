package com.santosediego.donorregistry.support;

import java.security.SecureRandom;

/**
 * Generates fictitious setup codes, without using the code under test. A new one on every call;
 * none is written in the tests.
 */
public final class TestSetupCodes {

	// Written again on purpose: a wrong alphabet in the application must not change the tests
	private static final String LETTERS = "ABCDEFGHJKMNPQRSTUVWXYZ";
	private static final String DIGITS = "23456789";

	private static final SecureRandom RANDOM = new SecureRandom();

	private TestSetupCodes() {
	}

	/** 8 valid characters, no hyphen. Always starts with a letter and a digit, so case matters. */
	public static String next() {
		return pick(LETTERS) + pick(DIGITS) + random(6);
	}

	/** This many valid characters. */
	public static String random(int length) {
		StringBuilder value = new StringBuilder(length);
		for (int i = 0; i < length; i++) {
			value.append(pick(LETTERS + DIGITS));
		}
		return value.toString();
	}

	/** XXXX-XXXX, as the system shows it. */
	public static String hyphenated(String code) {
		return code.substring(0, 4) + "-" + code.substring(4);
	}

	/** A valid code that differs from the given one in this position only. */
	public static String differingAt(String code, int position) {
		char other = code.charAt(position) == 'A' ? 'B' : 'A';
		return code.substring(0, position) + other + code.substring(position + 1);
	}

	private static String pick(String characters) {
		return String.valueOf(characters.charAt(RANDOM.nextInt(characters.length())));
	}
}
