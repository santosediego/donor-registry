package com.santosediego.donorregistry.auth.services;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;

import com.santosediego.donorregistry.auth.entities.UserAccount;
import com.santosediego.donorregistry.auth.repositories.UserAccountRepository;
import com.santosediego.donorregistry.auth.services.exceptions.SetupClosedException;
import com.santosediego.donorregistry.auth.services.exceptions.SetupCodeBlockedException;
import com.santosediego.donorregistry.auth.services.exceptions.SetupCodeRejectedException;
import com.santosediego.donorregistry.auth.services.exceptions.SetupCodeStorageException;

/**
 * The first use operations. Every one of them asks the database whether there is an administrator
 * (never a flag in memory) and goes through the one SetupCodeVerifier, so they share one counter.
 * Nothing typed (code, username, password) is logged or put in an exception.
 */
public class FirstUseService {

	private static final Logger LOG = LoggerFactory.getLogger(FirstUseService.class);

	private final UserAccountRepository accounts;
	private final SetupCodeVerifier verifier;
	private final SetupCodeFile file;
	private final UserAccountFactory factory;
	private final RecoveryCodeGenerator recoveryCodes;
	private final PasswordHasher hasher;

	public FirstUseService(UserAccountRepository accounts, SetupCodeVerifier verifier, SetupCodeFile file,
			UserAccountFactory factory, RecoveryCodeGenerator recoveryCodes, PasswordHasher hasher) {
		this.accounts = accounts;
		this.verifier = verifier;
		this.file = file;
		this.factory = factory;
		this.recoveryCodes = recoveryCodes;
		this.hasher = hasher;
	}

	/** The created administrator and its recovery code, to be shown once. RecoveryCode hides itself in toString. */
	public record CreatedAdministrator(Long id, RecoveryCode recoveryCode) {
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

	/**
	 * Creates the administrator and ends the first use. The order matters: the code is checked first
	 * and alone; the username and password rules only run after it is accepted, and a rule failure
	 * is not a wrong attempt and does not use the code up. The recovery code is born with the account:
	 * its hash goes in the same row, in the same insert.
	 */
	public CreatedAdministrator createAdministrator(String typedCode, String username, String password) {
		requireOpen();
		requireRightCode(typedCode);
		UserAccount account = factory.newAccount(username, password); // may throw InvalidAccountDataException
		RecoveryCode recoveryCode = recoveryCodes.next();
		account.setRecoveryCodeHash(hasher.hash(recoveryCode.secret()));
		Long id = save(account);
		finishSetup(id);
		return new CreatedAdministrator(id, recoveryCode);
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

	// Two requests can pass requireOpen together: the database accepts only one of them. The one that
	// loses sees the administrator of the other and gets the same answer as a system already set up.
	// The database error is dropped on purpose: it could quote values of the row.
	private Long save(UserAccount account) {
		try {
			return accounts.saveAndFlush(account).getId();
		} catch (DataIntegrityViolationException e) {
			if (accounts.count() > 0) {
				throw new SetupClosedException();
			}
			throw e;
		}
	}

	/**
	 * Ends the first use once the administrator is saved: forgets the code and deletes its file. Public
	 * because the restoration of a backup (another way to create the administrator) ends the first use
	 * the same way. The administrator is already saved: nothing here may undo that or fail the request.
	 */
	public void finishSetup(Long id) {
		verifier.forget();
		try {
			file.delete();
		} catch (SetupCodeStorageException e) {
			LOG.warn("Could not delete the setup code file; delete it by hand: {}", file.path().toAbsolutePath(), e);
		}
		LOG.info("Administrator created (id={}).", id);
	}
}
