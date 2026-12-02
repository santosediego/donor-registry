package com.santosediego.donorregistry.auth.services;

import com.santosediego.donorregistry.auth.repositories.UserAccountRepository;
import com.santosediego.donorregistry.auth.services.exceptions.SetupClosedException;
import com.santosediego.donorregistry.auth.services.exceptions.SetupCodeBlockedException;
import com.santosediego.donorregistry.auth.services.exceptions.SetupCodeRejectedException;

/**
 * The first use operations. Every one of them asks the database whether there is an administrator
 * (never a flag in memory) and goes through the one SetupCodeVerifier, so they share one counter.
 * Nothing typed (code, username, password) is logged or put in an exception.
 */
public class FirstUseService {

	private final UserAccountRepository accounts;
	private final SetupCodeVerifier verifier;

	public FirstUseService(UserAccountRepository accounts, SetupCodeVerifier verifier) {
		this.accounts = accounts;
		this.verifier = verifier;
	}

	/** True while there is no administrator. Does not count as an attempt and does not log. */
	public boolean isSetupRequired() {
		return accounts.count() == 0;
	}

	/** Returns normally when the code is right; creates nothing. */
	public void verifyCode(String typedCode) {
		requireOpen();
		requireRightCode(typedCode);
	}

	private void requireOpen() {
		if (accounts.count() > 0) {
			throw new SetupClosedException();
		}
	}

	private void requireRightCode(String typedCode) {
		switch (verifier.check(typedCode)) {
		case SetupCodeCheck.Accepted accepted -> {
		}
		case SetupCodeCheck.Rejected rejected -> throw new SetupCodeRejectedException(rejected.attemptsLeft());
		case SetupCodeCheck.Blocked blocked -> throw new SetupCodeBlockedException(blocked.retryAfter());
		case SetupCodeCheck.Unavailable unavailable -> throw new SetupClosedException();
		}
	}
}
