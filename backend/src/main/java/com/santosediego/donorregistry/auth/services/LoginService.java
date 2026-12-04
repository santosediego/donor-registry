package com.santosediego.donorregistry.auth.services;

import java.util.Optional;
import java.util.UUID;

import com.santosediego.donorregistry.auth.entities.UserAccount;
import com.santosediego.donorregistry.auth.repositories.UserAccountRepository;
import com.santosediego.donorregistry.auth.services.validation.UsernamePolicy;

/**
 * Checks username and password. An unknown username costs the same as a wrong password: the
 * password is then verified against a decoy hash, so the response time does not tell them apart.
 * Nothing typed is logged or put in an exception.
 */
public class LoginService {

	// Far above anything the account rules accept: only keeps huge texts away from normalization
	private static final int MAX_USERNAME_CHARS = 200;
	private static final int MAX_PASSWORD_CHARS = 1024;

	private final UserAccountRepository accounts;
	private final PasswordHasher passwordHasher;
	private final LoginAttemptLimiter limiter;
	private final String decoyHash;

	public LoginService(UserAccountRepository accounts, PasswordHasher passwordHasher, LoginAttemptLimiter limiter) {
		this.accounts = accounts;
		this.passwordHasher = passwordHasher;
		this.limiter = limiter;
		this.decoyHash = passwordHasher.hash(UUID.randomUUID().toString());
	}

	/** Returns the account id. Fails with InvalidCredentialsException or LoginBlockedException. */
	public Long authenticate(String remoteAddress, String username, String password) {
		return limiter.attempt(remoteAddress, () -> check(username, password));
	}

	private Optional<Long> check(String rawUsername, String rawPassword) {
		Optional<UserAccount> account = find(rawUsername);
		String password = rawPassword != null && rawPassword.length() <= MAX_PASSWORD_CHARS ? rawPassword : null;
		boolean matches = passwordHasher.matches(password,
				account.map(UserAccount::getPasswordHash).orElse(decoyHash),
				account.map(UserAccount::getId).orElse(null));
		return matches ? account.map(UserAccount::getId) : Optional.empty();
	}

	// Only a username that could exist reaches the database (PostgreSQL rejects a NUL character with an error)
	private Optional<UserAccount> find(String rawUsername) {
		if (rawUsername == null || rawUsername.length() > MAX_USERNAME_CHARS
				|| !UsernamePolicy.validate(rawUsername).isEmpty()) {
			return Optional.empty();
		}
		return accounts.findByUsername(UsernamePolicy.normalize(rawUsername));
	}
}
