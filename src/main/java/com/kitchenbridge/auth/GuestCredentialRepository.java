package com.kitchenbridge.auth;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface GuestCredentialRepository extends JpaRepository<GuestCredential, Long> {
    Optional<GuestCredential> findByTokenHash(String tokenHash);
}
