package com.shedplanner.auth.repository;

import com.shedplanner.auth.domain.UserAccount;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserAccountRepository extends JpaRepository<UserAccount, UUID> {

  Optional<UserAccount> findByUsername(String username);

  boolean existsByUsername(String username);

  boolean existsByEmail(String email);
}
