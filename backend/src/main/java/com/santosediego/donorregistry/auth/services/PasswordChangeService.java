package com.santosediego.donorregistry.auth.services;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.santosediego.donorregistry.auth.entities.UserAccount;
import com.santosediego.donorregistry.auth.repositories.UserAccountRepository;
import com.santosediego.donorregistry.auth.services.exceptions.InvalidNewPasswordException;
import com.santosediego.donorregistry.auth.services.exceptions.NotAuthenticatedException;
import com.santosediego.donorregistry.auth.services.validation.PasswordPolicy;

/**
 * Changes the password of the logged in account. The order matters: the current password is
 * checked first and alone (through the limiter); the rules of the new one only run after it is
 * accepted. Nothing typed and no hash is logged or put in an exception.
 */
public class PasswordChangeService {

	static final String SAME_AS_CURRENT = "A nova senha deve ser diferente da atual.";

	// Far above anything the password rules accept: only keeps huge texts away from normalization
	private static final int MAX_PASSWORD_CHARS = 1024;

	private static final Logger LOG = LoggerFactory.getLogger(PasswordChangeService.class);

	private final UserAccountRepository accounts;
	private final PasswordHasher passwordHasher;
	private final PasswordChangeAttemptLimiter limiter;

	public PasswordChangeService(UserAccountRepository accounts, PasswordHasher passwordHasher,
			PasswordChangeAttemptLimiter limiter) {
		this.accounts = accounts;
		this.passwordHasher = passwordHasher;
		this.limiter = limiter;
	}

	/**
	 * Fails with WrongCurrentPasswordException, PasswordChangeBlockedException or
	 * InvalidNewPasswordException, and then nothing is changed.
	 */
	public void change(Long accountId, String rawCurrentPassword, String rawNewPassword) {
		UserAccount account = accounts.findById(accountId).orElseThrow(NotAuthenticatedException::new);
		String currentPassword = rawCurrentPassword != null && rawCurrentPassword.length() <= MAX_PASSWORD_CHARS
				? rawCurrentPassword
				: null;
		limiter.attempt(accountId, () -> passwordHasher.matches(currentPassword, account.getPasswordHash(), accountId));

		List<String> errors = PasswordPolicy.validate(rawNewPassword, account.getUsername());
		// The current one was just accepted, so it IS the stored password: no second hash check needed
		if (errors.isEmpty()
				&& PasswordHasher.normalize(rawNewPassword).equals(PasswordHasher.normalize(currentPassword))) {
			errors = List.of(SAME_AS_CURRENT);
		}
		if (!errors.isEmpty()) {
			throw new InvalidNewPasswordException(errors);
		}

		account.setPasswordHash(passwordHasher.hash(rawNewPassword));
		accounts.saveAndFlush(account);
		LOG.info("Password changed (account id={}).", accountId);
	}
}
