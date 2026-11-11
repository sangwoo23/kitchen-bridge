package com.kitchenbridge.auth;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "guest_credentials", uniqueConstraints = @UniqueConstraint(name = "uk_guest_token_hash", columnNames = "token_hash"))
public class GuestCredential {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @OneToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "user_id", nullable = false, unique = true)
    public UserAccount user;
    // 비밀값 원문을 저장하지 않고 SHA-256 해시만 보관한다.
    @Column(name = "token_hash", nullable = false, updatable = false, length = 64) public String tokenHash;
    @Column(nullable = false, updatable = false) public Instant createdAt = Instant.now();
    protected GuestCredential() {}
    public GuestCredential(UserAccount user, String tokenHash) { this.user = user; this.tokenHash = tokenHash; }
}
