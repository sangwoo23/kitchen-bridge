package com.kitchenbridge.auth;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "user_accounts", uniqueConstraints = @UniqueConstraint(name = "uk_account_email", columnNames = "email"))
public class UserAccount {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(nullable = false, length = 254) public String email;
    @Column(nullable = false, length = 100) public String passwordHash;
    @Column(nullable = false, length = 80) public String displayName;
    @Column(nullable = false, updatable = false) public Instant createdAt = Instant.now();
    protected UserAccount() {}
    public UserAccount(String email, String passwordHash, String displayName) {
        this.email = email; this.passwordHash = passwordHash; this.displayName = displayName;
    }
    public Long getId() { return id; }
    public String getDisplayName() { return displayName; }
}
