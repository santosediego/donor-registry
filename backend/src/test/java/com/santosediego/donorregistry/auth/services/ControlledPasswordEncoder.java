package com.santosediego.donorregistry.auth.services;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.LongSupplier;

import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * A password algorithm the test controls: it can hold every call inside until released, so the slots
 * of a PasswordHasher stay taken without any sleep. Also counts the calls and how many ran at once.
 */
public class ControlledPasswordEncoder implements PasswordEncoder {

	private final PasswordEncoder delegate;
	private final Semaphore arrivals = new Semaphore(0);
	private final AtomicInteger calls = new AtomicInteger();
	private final AtomicInteger inside = new AtomicInteger();
	private final AtomicInteger mostInside = new AtomicInteger();
	private final ExecutorService holders = Executors.newCachedThreadPool();
	private final List<Future<?>> held = new ArrayList<>();

	private volatile CountDownLatch gate;
	private volatile RuntimeException failure;

	public ControlledPasswordEncoder(PasswordEncoder delegate) {
		this.delegate = delegate;
	}

	/** An encoder over the real Argon2id, for the tests that need real hashes. */
	public static ControlledPasswordEncoder argon2() {
		return new ControlledPasswordEncoder(PasswordHasher.argon2());
	}

	/** A hasher that uses this encoder, for tests outside this package. */
	public PasswordHasher hasher(int maxConcurrent, Duration maxWait) {
		return new PasswordHasher(maxConcurrent, maxWait, this, System::nanoTime);
	}

	PasswordHasher hasher(int maxConcurrent, Duration maxWait, LongSupplier nanoTime) {
		return new PasswordHasher(maxConcurrent, maxWait, this, nanoTime);
	}

	/** From now on every call stays inside until release(). */
	public void hold() {
		arrivals.drainPermits();
		gate = new CountDownLatch(1);
	}

	/** Takes this many slots of the hasher and keeps them until release(). */
	public void occupy(PasswordHasher hasher, int slots) throws Exception {
		hold();
		for (int i = 0; i < slots; i++) {
			held.add(holders.submit(() -> hasher.hash("holder-password")));
		}
		awaitArrivals(slots);
	}

	public void awaitArrivals(int count) throws InterruptedException {
		if (!arrivals.tryAcquire(count, 10, TimeUnit.SECONDS)) {
			throw new AssertionError("The algorithm was not reached " + count + " time(s).");
		}
	}

	/** Lets every held call finish and waits for the ones started by occupy(). */
	public void release() throws Exception {
		CountDownLatch current = gate;
		gate = null;
		if (current != null) {
			current.countDown();
		}
		for (Future<?> future : held) {
			future.get(10, TimeUnit.SECONDS);
		}
		held.clear();
	}

	public void failNextCall(RuntimeException exception) {
		failure = exception;
	}

	public int calls() {
		return calls.get();
	}

	public int mostInside() {
		return mostInside.get();
	}

	@Override
	public String encode(CharSequence rawPassword) {
		enter();
		try {
			return delegate.encode(rawPassword);
		} finally {
			inside.decrementAndGet();
		}
	}

	@Override
	public boolean matches(CharSequence rawPassword, String encodedPassword) {
		enter();
		try {
			return delegate.matches(rawPassword, encodedPassword);
		} finally {
			inside.decrementAndGet();
		}
	}

	@Override
	public boolean upgradeEncoding(String encodedPassword) {
		return delegate.upgradeEncoding(encodedPassword);
	}

	private void enter() {
		RuntimeException toThrow = failure;
		if (toThrow != null) {
			failure = null;
			throw toThrow;
		}
		calls.incrementAndGet();
		mostInside.accumulateAndGet(inside.incrementAndGet(), Math::max);
		CountDownLatch current = gate;
		arrivals.release();
		if (current != null) {
			try {
				if (!current.await(10, TimeUnit.SECONDS)) {
					// A call got in that should not have: open the gate, so the next ones do not wait too
					current.countDown();
					throw new AssertionError("The held call was never released.");
				}
			} catch (InterruptedException e) {
				throw new AssertionError(e);
			}
		}
	}
}
