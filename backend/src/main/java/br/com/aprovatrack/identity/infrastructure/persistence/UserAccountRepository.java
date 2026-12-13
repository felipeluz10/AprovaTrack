package br.com.aprovatrack.identity.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.Optional;
import java.util.UUID;

public interface UserAccountRepository extends JpaRepository<UserAccountEntity, UUID> {
    Optional<UserAccountEntity> findByEmailIgnoreCase(String email);
    @Query(value = "SELECT id FROM app.identity_bootstrap_lock WHERE id = 1 FOR UPDATE", nativeQuery = true)
    Integer lockBootstrap();
}