package com.santosediego.donorregistry.auth.services;

/**
 * Holds the setup code in use and checks what was typed. Every first use operation must go through
 * the same instance, so that they share one attempt counter.
 */
public class SetupCodeVerifier {

	private final AttemptLimiter limiter;

	// volatile: written by the startup thread, read by the threads that check
	private volatile SetupCode code;

	public SetupCodeVerifier(AttemptLimiter limiter) {
		this.limiter = limiter;
	}

	/** From now on, this is the code to be typed. */
	public void use(SetupCode newCode) {
		code = newCode;
	}

	/**
	 * The setup is over: from now on there is no code, and every check answers Unavailable. The
	 * attempt counter needs no reset: the right code that ended the setup already cleared it.
	 */
	public void forget() {
		code = null;
	}

	/**
	 * Anything that is not the code counts as an attempt, including null and empty. Without a loaded
	 * code the answer is Unavailable and nothing is counted.
	 */
	public SetupCodeCheck check(String typed) {
		SetupCode current = code;
		if (current == null) {
			return new SetupCodeCheck.Unavailable();
		}
		return limiter.attempt(() -> current.matches(typed));
	}
}
