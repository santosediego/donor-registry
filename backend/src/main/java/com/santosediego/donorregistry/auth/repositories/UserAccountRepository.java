package com.santosediego.donorregistry.auth.repositories;

import java.time.Instant;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import com.santosediego.donorregistry.auth.entities.UserAccount;

public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {

	// Receives the normalized username, see UsernamePolicy
	Optional<UserAccount> findByUsername(String username);

	// The administrator: the table holds at most one row
	Optional<UserAccount> findFirstByOrderByIdAsc();

	/**
	 * Writes the new password hash and the new recovery code hash in one statement, only if the
	 * stored recovery code hash is still the one that was checked. Returns the rows changed: 0 when
	 * another request used the code first. @PreUpdate does not run for a query: updatedAt is given.
	 */
	@Transactional
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("UPDATE UserAccount a SET a.passwordHash = :passwordHash, a.recoveryCodeHash = :newCodeHash, "
			+ "a.updatedAt = :updatedAt WHERE a.id = :id AND a.recoveryCodeHash = :usedCodeHash")
	int replacePasswordAndRecoveryCode(@Param("id") Long id, @Param("usedCodeHash") String usedCodeHash,
			@Param("passwordHash") String passwordHash, @Param("newCodeHash") String newCodeHash,
			@Param("updatedAt") Instant updatedAt);
}
