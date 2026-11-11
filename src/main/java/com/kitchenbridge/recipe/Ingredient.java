package com.kitchenbridge.recipe;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "ingredients")
public class Ingredient {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "version_id", nullable = false) public RecipeVersion version;
    @Column(nullable = false) public int position;
    @Column(nullable = false, length = 150) public String name;
    @Column(precision = 16, scale = 4) public BigDecimal quantity;
    @Column(length = 40) public String unit;
    @Column(length = 500) public String note;
    protected Ingredient() {}
    public Ingredient(RecipeVersion version, int position, String name, BigDecimal quantity, String unit, String note) {
        this.version = version; this.position = position; this.name = name; this.quantity = quantity; this.unit = unit; this.note = note;
    }
}
