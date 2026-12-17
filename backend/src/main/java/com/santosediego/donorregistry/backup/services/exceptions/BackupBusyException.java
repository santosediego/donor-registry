package com.santosediego.donorregistry.backup.services.exceptions;

import java.time.Duration;

/** Only one key derivation runs at a time (it uses a lot of memory): the others wait and try again. */
public class BackupBusyException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	private final Duration retryAfter;

	public BackupBusyException(Duration retryAfter) {
		super("Another key derivation is running.");
		this.retryAfter = retryAfter;
	}

	public Duration getRetryAfter() {
		return retryAfter;
	}
}
