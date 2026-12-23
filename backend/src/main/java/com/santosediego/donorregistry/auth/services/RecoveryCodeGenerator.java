package com.santosediego.donorregistry.auth.services;

import java.security.SecureRandom;

/** Draws new recovery codes: 16 characters out of 32, 80 bits. */
public class RecoveryCodeGenerator {

	// Declared as SecureRandom, not Random: a predictable generator does not even compile here
	private final SecureRandom random = new SecureRandom();

	public RecoveryCode next() {
		StringBuilder value = new StringBuilder(RecoveryCode.LENGTH);
		for (int i = 0; i < RecoveryCode.LENGTH; i++) {
			// nextInt(bound) gives every character the same chance
			value.append(RecoveryCode.ALPHABET.charAt(random.nextInt(RecoveryCode.ALPHABET.length())));
		}
		return RecoveryCode.parse(value.toString())
				.orElseThrow(() -> new IllegalStateException("The generated recovery code is not well formed."));
	}
}
