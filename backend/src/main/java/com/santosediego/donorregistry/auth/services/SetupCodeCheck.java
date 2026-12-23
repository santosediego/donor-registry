package com.santosediego.donorregistry.auth.services;

import java.time.Duration;

/**
 * Result of checking a typed setup code. Sealed: these are the only cases, so a switch over it
 * must handle every one of them. No case carries a code.
 */
public sealed interface SetupCodeCheck {

	/** The code is right. */
	record Accepted() implements SetupCodeCheck {
	}

	/** Wrong code; this many attempts remain before a lock. Always at least 1. */
	record Rejected(int attemptsLeft) implements SetupCodeCheck {
	}

	/** Too many wrong attempts: nothing is checked until this time has passed. */
	record Blocked(Duration retryAfter) implements SetupCodeCheck {
	}

	/** No code is loaded: there is an administrator, or the startup has not finished. */
	record Unavailable() implements SetupCodeCheck {
	}
}
