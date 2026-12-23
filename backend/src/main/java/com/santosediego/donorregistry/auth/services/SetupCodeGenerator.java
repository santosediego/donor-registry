package com.santosediego.donorregistry.auth.services;

import java.security.SecureRandom;

/** Draws new setup codes: 8 characters out of 31, about 39.6 bits. */
public class SetupCodeGenerator {

	// Declared as SecureRandom, not Random: a predictable generator does not even compile here
	private final SecureRandom random = new SecureRandom();

	public SetupCode next() {
		StringBuilder value = new StringBuilder(SetupCode.LENGTH);
		for (int i = 0; i < SetupCode.LENGTH; i++) {
			// nextInt(bound) gives every character the same chance
			value.append(SetupCode.ALPHABET.charAt(random.nextInt(SetupCode.ALPHABET.length())));
		}
		return SetupCode.parse(value.toString())
				.orElseThrow(() -> new IllegalStateException("The generated setup code is not well formed."));
	}
}
