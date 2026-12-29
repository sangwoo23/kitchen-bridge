package com.kitchenbridge.recipe;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class RecipeModels {
    private RecipeModels() {}
    public record IngredientInput(@NotBlank @Size(max = 150) String name,
                                  @DecimalMin(value = "0", inclusive = false) @Digits(integer = 12, fraction = 4) BigDecimal quantity,
                                  @Size(max = 40) String unit,
                                  @Size(max = 500) String note) {}
    public record Content(@NotBlank @Size(max = 150) String name,
                          @Size(max = 80) String category,
                          @DecimalMin(value = "0", inclusive = false) @Digits(integer = 12, fraction = 4) BigDecimal servings,
                          @NotNull @Size(max = 100) List<@NotNull @Valid IngredientInput> ingredients,
                          @NotNull @Size(max = 100) List<@NotBlank @Size(max = 2000) String> steps,
                          @Size(max = 500) String changeNote) {}
    public record CreateRequest(@NotNull SourceType sourceType,
                                @Size(max = 30000) String sourceText,
                                @Size(max = 2048) String sourceUrl,
                                @NotNull @Valid Content content) {}
    public record UpdateRequest(@NotNull @Min(1) Integer expectedVersionNo,
                                @NotNull @Valid Content content) {}
    public record RestoreRequest(@NotNull @Min(1) Integer expectedVersionNo) {}
    public record ScaleRequest(@DecimalMin(value = "0", inclusive = false) @Digits(integer = 12, fraction = 4) BigDecimal targetServings,
                               @Min(0) Integer ingredientIndex,
                               @DecimalMin(value = "0", inclusive = false) @Digits(integer = 12, fraction = 4) BigDecimal targetQuantity) {}
    public record VersionView(int versionNo, String name, String category, BigDecimal servings,
                              List<IngredientInput> ingredients, List<String> steps, String changeNote, Instant createdAt) {}
    public record RecipeView(Long id, SourceType sourceType, String sourceText, String sourceUrl,
                             int currentVersionNo, Instant createdAt, VersionView version) {}
    public record RecipeSummary(Long id, String name, String category, BigDecimal servings, int currentVersionNo, Instant createdAt, Instant updatedAt, List<IngredientInput> ingredients) {}
    public record SearchResult(List<RecipeSummary> items, int page, int size, long totalItems, int totalPages) {}
    public record ScaleResult(int sourceVersionNo, BigDecimal factor, BigDecimal servings,
                              List<IngredientInput> ingredients, List<String> steps, String message) {}
}
