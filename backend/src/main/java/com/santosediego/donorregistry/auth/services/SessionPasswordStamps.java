package com.santosediego.donorregistry.auth.services;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.santosediego.donorregistry.auth.repositories.UserAccountRepository;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

/**
 * Ends every session opened with a password that is no longer the account's password.
 *
 * At login, the session keeps the account id and a stamp: the SHA-256 of the password hash (never
 * the password, never the hash itself). On every request the stamp is compared with the hash in
 * the database. Argon2 salts every hash, so ANY password change, by this server or by another
 * process working on the same database, gives a new hash and ends the sessions of the old one.
 *
 * A session without a stamp is left alone, like LoginSessions.expireOrRenew does with a session
 * without its times: every real login writes the stamp; only the simulated login of some tests
 * (an Authentication without a login) has none.
 */
public class SessionPasswordStamps {

	private static final String ACCOUNT_ID = SessionPasswordStamps.class.getName() + ".accountId";
	private static final String STAMP = SessionPasswordStamps.class.getName() + ".stamp";

	private static final Logger LOG = LoggerFactory.getLogger(SessionPasswordStamps.class);

	private final UserAccountRepository accounts;

	public SessionPasswordStamps(UserAccountRepository accounts) {
		this.accounts = accounts;
	}

	/** Right after the login: remembers which password opened this session. */
	public void record(HttpServletRequest request, Long accountId) {
		HttpSession session = request.getSession(false);
		if (session == null) {
			return;
		}
		Optional<byte[]> stamp = currentStamp(accountId);
		if (stamp.isEmpty()) {
			invalidate(session); // the account is already gone
			return;
		}
		session.setAttribute(ACCOUNT_ID, accountId);
		session.setAttribute(STAMP, stamp.get());
	}

	/**
	 * Called on every request, before Spring Security reads the session. Never creates a session and
	 * finds the account by the id kept with the stamp, not by the security context.
	 */
	public void checkOrEnd(HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		if (session == null) {
			return;
		}
		try {
			if (session.getAttribute(ACCOUNT_ID) instanceof Long accountId
					&& session.getAttribute(STAMP) instanceof byte[] stamp) {
				boolean samePassword = currentStamp(accountId)
						.map(current -> MessageDigest.isEqual(current, stamp))
						.orElse(false);
				if (!samePassword) {
					session.invalidate();
					LOG.info("Session ended: the password changed (account id={}).", accountId);
				}
			}
		} catch (IllegalStateException e) {
			// Another request invalidated it in the meantime: nothing left to do
		}
	}

	/** After the password change, for the session that made it: a new id (against fixation) and a new stamp. */
	public void renew(HttpServletRequest request, Long accountId) {
		if (request.getSession(false) == null) {
			return;
		}
		request.changeSessionId();
		record(request, accountId);
	}

	private Optional<byte[]> currentStamp(Long accountId) {
		return accounts.findById(accountId).map(account -> sha256(account.getPasswordHash()));
	}

	private static byte[] sha256(String passwordHash) {
		try {
			return MessageDigest.getInstance("SHA-256").digest(passwordHash.getBytes(StandardCharsets.UTF_8));
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException("SHA-256 is required by every Java platform.", e);
		}
	}

	private static void invalidate(HttpSession session) {
		try {
			session.invalidate();
		} catch (IllegalStateException e) {
			// Already invalidated by another request
		}
	}
}
