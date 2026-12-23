package com.santosediego.donorregistry.support;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

/** A clock that only moves when the test tells it to, so no test has to sleep. */
public final class MutableClock extends Clock {

	private volatile Instant now = Instant.parse("2030-01-01T12:00:00Z");

	/** Moves forward; a negative duration moves back. */
	public void advance(Duration duration) {
		now = now.plus(duration);
	}

	@Override
	public Instant instant() {
		return now;
	}

	@Override
	public ZoneId getZone() {
		return ZoneOffset.UTC;
	}

	@Override
	public Clock withZone(ZoneId zone) {
		throw new UnsupportedOperationException("Tests use instants only.");
	}
}
