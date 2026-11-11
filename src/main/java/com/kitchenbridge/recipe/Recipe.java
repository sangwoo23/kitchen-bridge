package com.kitchenbridge.recipe;

import com.kitchenbridge.auth.UserAccount;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "recipes")
public class Recipe {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "owner_id", nullable = false) public UserAccount owner;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) public SourceType sourceType;
    @Column(columnDefinition = "TEXT", updatable = false) public String sourceText;
    @Column(length = 2048, updatable = false) public String sourceUrl;
    @Column(nullable = false) public int currentVersionNo;
    @Column(nullable = false, updatable = false) public Instant createdAt = Instant.now();
    public Instant deletedAt;
    @Version public long lockVersion;
    protected Recipe() {}
    public Recipe(UserAccount owner, SourceType sourceType, String sourceText, String sourceUrl) {
        this.owner = owner; this.sourceType = sourceType; this.sourceText = sourceText; this.sourceUrl = sourceUrl;
    }
}
