package com.santosediego.donorregistry.auth.services;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.santosediego.donorregistry.auth.entities.UserAccount;
import com.santosediego.donorregistry.auth.repositories.UserAccountRepository;
import com.santosediego.donorregistry.auth.services.validation.PasswordPolicy;

/**
 * The administrator reset command, for whoever runs the server (a terminal, never an endpoint).
 * Sets a new password (read without echo, typed twice) and a new recovery code, which is shown once
 * on the terminal after it is saved. Deletes nothing and does not create an administrator.
 * Uses the same PasswordPolicy and PasswordHasher as the first use and the password change.
 * The password, the hashes and the code are never logged or put in an exception.
 */
public class AdminResetCommand {

	public static final int EXIT_OK = 0;
	public static final int EXIT_FAILED = 1;

	private static final Logger LOG = LoggerFactory.getLogger(AdminResetCommand.class);

	private final UserAccountRepository accounts;
	private final PasswordHasher passwordHasher;
	private final RecoveryCodeGenerator generator;
	private final AdminTerminal terminal;

	public AdminResetCommand(UserAccountRepository accounts, PasswordHasher passwordHasher,
			RecoveryCodeGenerator generator, AdminTerminal terminal) {
		this.accounts = accounts;
		this.passwordHasher = passwordHasher;
		this.generator = generator;
		this.terminal = terminal;
	}

	/** Returns the exit code of the process: 0 when the administrator was reset, 1 otherwise (nothing changed). */
	public int run() {
		if (!terminal.isInteractive()) {
			return refuse("Este comando precisa de um terminal interativo: a senha é digitada sem eco e nunca vem "
					+ "por argumento nem por entrada redirecionada. No Docker, use a opção -it.");
		}
		Optional<UserAccount> found = accounts.findFirstByOrderByIdAsc();
		if (found.isEmpty()) {
			return refuse("Não há administrador. Use a configuração inicial do sistema (primeiro uso).");
		}
		UserAccount account = found.get();

		String newPassword = readConfirmedPassword();
		if (newPassword == null) {
			return EXIT_FAILED;
		}
		List<String> errors = PasswordPolicy.validate(newPassword, account.getUsername());
		if (!errors.isEmpty()) {
			errors.forEach(error -> terminal.show(error));
			return refuse("A senha não foi alterada.");
		}

		RecoveryCode next = generator.next();
		account.setPasswordHash(passwordHasher.hash(newPassword));
		account.setRecoveryCodeHash(passwordHasher.hash(next.secret()));
		try {
			// One save: both hashes or none. The code is shown only after this returns.
			accounts.saveAndFlush(account);
		} catch (RuntimeException e) {
			// Only the type: the message of a database error could quote values of the row
			LOG.error("Administrator reset failed (account id={}): {}", account.getId(), e.getClass().getName());
			return refuse("Não foi possível gravar. Nada foi alterado.");
		}
		LOG.info("Administrator reset (account id={}).", account.getId());
		terminal.show("");
		terminal.show("Senha redefinida. Novo código de recuperação (aparece só esta vez, anote agora):");
		terminal.show("");
		terminal.show("    " + next.formatted());
		terminal.show("");
		terminal.show("O código de recuperação anterior deixou de valer.");
		return EXIT_OK;
	}

	// Null when the two typings are missing or differ (already explained on the terminal)
	private String readConfirmedPassword() {
		char[] first = terminal.readPassword("Nova senha: ");
		char[] second = first == null ? null : terminal.readPassword("Repita a nova senha: ");
		try {
			if (first == null || second == null) {
				refuse("Entrada encerrada. A senha não foi alterada.");
				return null;
			}
			if (!Arrays.equals(first, second)) {
				refuse("As duas senhas são diferentes. A senha não foi alterada.");
				return null;
			}
			return new String(first);
		} finally {
			if (first != null) {
				Arrays.fill(first, '\0');
			}
			if (second != null) {
				Arrays.fill(second, '\0');
			}
		}
	}

	private int refuse(String message) {
		terminal.show(message);
		return EXIT_FAILED;
	}
}
