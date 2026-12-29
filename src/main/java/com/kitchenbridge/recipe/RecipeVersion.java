package com.kitchenbridge.recipe;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "recipe_versions", uniqueConstraints = @UniqueConstraint(name = "uk_recipe_version", columnNames = {"recipe_id", "version_no"}))
public class RecipeVersion {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "recipe_id", nullable = false) public Recipe recipe;
    @Column(nullable = false) public int versionNo;
    @Column(nullable = false, length = 150) public String name;
    @Column(nullable = false, length = 80) public String category;
    @Column(precision = 16, scale = 4) public BigDecimal servings;
    @Column(length = 500) public String changeNote;
    @Column(nullable = false, updatable = false) public Instant createdAt = Instant.now();
    @OneToMany(mappedBy = "version", cascade = CascadeType.ALL) @OrderBy("position ASC")
    @org.hibernate.annotations.BatchSize(size=100)
    public List<Ingredient> ingredients = new ArrayList<>();
    @ElementCollection
    @CollectionTable(name = "recipe_steps", joinColumns = @JoinColumn(name = "version_id"))
    @OrderColumn(name = "step_order")
    @Column(name = "step_text", nullable = false, columnDefinition = "TEXT")
    @org.hibernate.annotations.BatchSize(size=50)
    public List<String> steps = new ArrayList<>();
    protected RecipeVersion() {}
    public RecipeVersion(Recipe recipe, int versionNo, String name, String category, BigDecimal servings, String changeNote) {
        this.recipe = recipe; this.versionNo = versionNo; this.name = name; this.category = category;
        this.servings = servings; this.changeNote = changeNote;
    }
}
