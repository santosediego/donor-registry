package com.santosediego.donorregistry.auth.repositories;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.santosediego.donorregistry.auth.entities.UserAccount;

public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {

	// Receives the normalized username, see UsernamePolicy
	Optional<UserAccount> findByUsername(String username);
}
