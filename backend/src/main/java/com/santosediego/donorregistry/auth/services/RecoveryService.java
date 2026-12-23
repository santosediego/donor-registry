package com.santosediego.donorregistry.auth.services;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.santosediego.donorregistry.auth.entities.UserAccount;
import com.santosediego.donorregistry.auth.repositories.UserAccountRepository;
import com.santosediego.donorregistry.auth.services.exceptions.InvalidNewPasswordException;
import com.santosediego.donorregistry.auth.services.exceptions.InvalidRecoveryCodeException;
import com.santosediego.donorregistry.auth.services.validation.PasswordPolicy;

/**
 * Resets the administrator's password with the recovery code, without a login. The order matters:
 * the code is checked first and alone (through the limiter); the rules of the new password only run
 * after it is accepted, and a rule failure does not use the code up. On success the used code stops
 * working and a new one is returned, to be shown once. Nothing typed and no hash is logged or put in
 * an exception.
 */
public class RecoveryService {

	// What a malformed or missing code is hashed as, so every counted attempt costs one Argon2
	private static final String DECOY_CODE = "0000000000000000";

	private static final Logger LOG = LoggerFactory.getLogger(RecoveryService.class);

	private final UserAccountRepository accounts;
	private final PasswordHasher passwordHasher;
	private final RecoveryAttemptLimiter limiter;
	private final RecoveryCodeGenerator generator;
	private final String decoyHash;

	public RecoveryService(UserAccountRepository accounts, PasswordHasher passwordHasher,
			RecoveryAttemptLimiter limiter, RecoveryCodeGenerator generator) {
		this.accounts = accounts;
		this.passwordHasher = passwordHasher;
		this.limiter = limiter;
		this.generator = generator;
		this.decoyHash = passwordHasher.hash(generator.next().secret());
	}

	/**
	 * Returns the new recovery code. Fails with InvalidRecoveryCodeException, RecoveryBlockedException
	 * or InvalidNewPasswordException, and then nothing is changed.
	 */
	public RecoveryCode reset(String remoteAddress, String typedCode, String rawNewPassword) {
		UserAccount account = limiter.attempt(remoteAddress, () -> check(typedCode));

		List<String> errors = PasswordPolicy.validate(rawNewPassword, account.getUsername());
		if (!errors.isEmpty()) {
			throw new InvalidNewPasswordException(errors);
		}

		RecoveryCode next = generator.next();
		// One statement writes both hashes, and only while the used code is still the stored one:
		// of two requests with the same code, the second finds no row and gets the same refusal
		int changed = accounts.replacePasswordAndRecoveryCode(account.getId(), account.getRecoveryCodeHash(),
				passwordHasher.hash(rawNewPassword), passwordHasher.hash(next.secret()), Instant.now());
		if (changed != 1) {
			throw new InvalidRecoveryCodeException();
		}
		LOG.info("Password reset with the recovery code (account id={}).", account.getId());
		return next;
	}

	// The account when the code is right. Exactly one Argon2 whatever the case (wrong, malformed,
	// no administrator, administrator without a code), so the response time does not tell them apart.
	private Optional<UserAccount> check(String typedCode) {
		Optional<RecoveryCode> code = RecoveryCode.parse(typedCode);
		Optional<UserAccount> account = accounts.findFirstByOrderByIdAsc()
				.filter(found -> found.getRecoveryCodeHash() != null);
		boolean matches = passwordHasher.matches(code.map(RecoveryCode::secret).orElse(DECOY_CODE),
				account.map(UserAccount::getRecoveryCodeHash).orElse(decoyHash),
				account.map(UserAccount::getId).orElse(null));
		return matches && code.isPresent() ? account : Optional.empty();
	}
}
