package com.kitchenbridge.recipe;

import com.kitchenbridge.auth.UserAccount;
import com.kitchenbridge.auth.UserAccountRepository;
import com.kitchenbridge.common.AppException;
import com.kitchenbridge.common.Messages;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import static com.kitchenbridge.recipe.RecipeModels.*;

@Service
public class RecipeService {
    private final RecipeRepository recipes;
    private final RecipeVersionRepository versions;
    private final UserAccountRepository users;
    private final Messages messages;
    public RecipeService(RecipeRepository recipes, RecipeVersionRepository versions, UserAccountRepository users, Messages messages) {
        this.recipes = recipes; this.versions = versions; this.users = users; this.messages = messages;
    }
    private Recipe owned(Long userId, Long id) {
        return recipes.findByIdAndOwnerIdAndDeletedAtIsNull(id, userId)
                .orElseThrow(() -> AppException.notFound("error.recipeNotFound"));
    }
    private Recipe locked(Long userId, Long id) {
        return recipes.lockOwned(id, userId).orElseThrow(() -> AppException.notFound("error.recipeNotFound"));
    }
    private RecipeVersion version(Recipe recipe, int versionNo) {
        return versions.findByRecipeIdAndVersionNo(recipe.id, versionNo)
                .orElseThrow(() -> AppException.notFound("error.versionNotFound"));
    }
    private void checkVersion(Recipe recipe, int expected) {
        if (recipe.currentVersionNo != expected)
            throw AppException.conflict("error.versionConflict");
    }
    private RecipeVersion saveVersion(Recipe recipe, int number, Content content) {
        String category = content.category() == null ? "" : content.category().trim();
        RecipeVersion version = new RecipeVersion(recipe, number, content.name().trim(), category,
                content.servings(), content.changeNote());
        for (int i = 0; i < content.ingredients().size(); i++) {
            IngredientInput item = content.ingredients().get(i);
            version.ingredients.add(new Ingredient(version, i, item.name().trim(), item.quantity(), item.unit(), item.note()));
        }
        version.steps.addAll(content.steps().stream().map(String::trim).toList());
        return versions.save(version);
    }
    private VersionView view(RecipeVersion v) {
        List<IngredientInput> ingredients = v.ingredients.stream()
                .map(i -> new IngredientInput(i.name, i.quantity, i.unit, i.note)).toList();
        return new VersionView(v.versionNo, v.name, v.category, v.servings, ingredients,
                List.copyOf(v.steps), v.changeNote, v.createdAt);
    }
    private RecipeView view(Recipe r, RecipeVersion v) {
        return new RecipeView(r.id, r.sourceType, r.sourceText, r.sourceUrl, r.currentVersionNo, r.createdAt, view(v));
    }
    @Transactional
    public RecipeView create(Long userId, CreateRequest request) {
        UserAccount owner = users.findById(userId).orElseThrow(() -> AppException.notFound("error.userNotFound"));
        if (request.sourceType() != SourceType.MANUAL && (request.sourceText() == null || request.sourceText().isBlank()))
            throw AppException.badRequest("error.sourceRequired");
        if (request.sourceUrl() != null && !request.sourceUrl().isBlank()) {
            try {
                java.net.URI link = java.net.URI.create(request.sourceUrl());
                if (link.getHost()==null || link.getRawUserInfo()!=null ||
                    !("https".equalsIgnoreCase(link.getScheme()) || "http".equalsIgnoreCase(link.getScheme())))
                    throw new IllegalArgumentException();
            } catch (IllegalArgumentException ex) {
                throw AppException.badRequest("error.sourceUrl");
            }
        }
        Recipe recipe = new Recipe(owner, request.sourceType(), request.sourceText(), request.sourceUrl());
        recipe.currentVersionNo = 1;
        recipes.save(recipe);
        return view(recipe, saveVersion(recipe, 1, request.content()));
    }
    @Transactional(readOnly = true)
    public RecipeView get(Long userId, Long id) {
        Recipe recipe = owned(userId, id);
        return view(recipe, version(recipe, recipe.currentVersionNo));
    }
    @Transactional(readOnly = true)
    public SearchResult search(Long userId, String name, String ingredient, String category, int page, int size) {
        if (page < 0 || (long) page * size > Integer.MAX_VALUE || size < 1 || size > 100) throw AppException.badRequest("error.pageRange");
        var result = recipes.search(userId, clean(name), clean(ingredient), clean(category), PageRequest.of(page, size));
        List<RecipeSummary> items = result.getContent().stream().map(v -> {
            return new RecipeSummary(v.recipe.id, v.name, v.category, v.servings, v.versionNo, v.recipe.createdAt,
                    v.createdAt, v.ingredients.stream().map(i -> new IngredientInput(i.name,i.quantity,i.unit,i.note)).toList());
        }).toList();
        return new SearchResult(items, page, size, result.getTotalElements(), result.getTotalPages());
    }
    private String clean(String value) { return value == null ? "" : value.trim(); }
    @Transactional
    public RecipeView update(Long userId, Long id, UpdateRequest request) {
        Recipe recipe = locked(userId, id);
        checkVersion(recipe, request.expectedVersionNo());
        int next = recipe.currentVersionNo + 1;
        RecipeVersion saved = saveVersion(recipe, next, request.content());
        recipe.currentVersionNo = next;
        return view(recipe, saved);
    }
    @Transactional(readOnly = true)
    public List<VersionView> history(Long userId, Long id) {
        Recipe recipe = owned(userId, id);
        return versions.findByRecipeIdOrderByVersionNoDesc(recipe.id).stream().map(this::view).toList();
    }
    @Transactional(readOnly = true)
    public RecipeView getVersion(Long userId, Long id, int versionNo) {
        Recipe recipe = owned(userId, id);
        return view(recipe, version(recipe, versionNo));
    }
    @Transactional
    public RecipeView restore(Long userId, Long id, int versionNo, RestoreRequest request) {
        Recipe recipe = locked(userId, id);
        checkVersion(recipe, request.expectedVersionNo());
        VersionView previous = view(version(recipe, versionNo));
        Content content = new Content(previous.name(), previous.category(), previous.servings(), previous.ingredients(), previous.steps(),
                messages.text("message.restore", versionNo));
        int next = recipe.currentVersionNo + 1;
        RecipeVersion saved = saveVersion(recipe, next, content);
        recipe.currentVersionNo = next;
        return view(recipe, saved);
    }
    @Transactional
    public void delete(Long userId, Long id, Integer expected) {
        Recipe recipe = locked(userId, id);
        if (expected != null) checkVersion(recipe, expected);
        recipe.deletedAt = Instant.now(); // 원본과 모든 버전은 DB에 남긴다.
    }
    @Transactional(readOnly = true)
    public ScaleResult scale(Long userId, Long id, ScaleRequest request) {
        Recipe recipe = owned(userId, id);
        RecipeVersion v = version(recipe, recipe.currentVersionNo);
        boolean byServings = request.targetServings() != null;
        boolean byIngredient = request.ingredientIndex() != null || request.targetQuantity() != null;
        if (byServings == byIngredient || (byIngredient && (request.ingredientIndex() == null || request.targetQuantity() == null)))
            throw AppException.badRequest("error.scaleMode");
        BigDecimal factor;
        if (byServings) {
            if (v.servings == null || v.servings.signum() <= 0)
                throw AppException.badRequest("error.servingsMissing");
            factor = request.targetServings().divide(v.servings, MathContext.DECIMAL128);
        } else {
            int index = request.ingredientIndex();
            if (index < 0 || index >= v.ingredients.size()) throw AppException.badRequest("error.ingredientIndex");
            BigDecimal original = v.ingredients.get(index).quantity;
            if (original == null || original.signum() <= 0) throw AppException.badRequest("error.ingredientQuantity");
            factor = request.targetQuantity().divide(original, MathContext.DECIMAL128);
        }
        List<IngredientInput> items = new ArrayList<>();
        for (Ingredient i : v.ingredients) items.add(new IngredientInput(i.name, scaled(i.quantity, factor), i.unit, i.note));
        BigDecimal servings = byServings ? request.targetServings() : scaled(v.servings, factor);
        return new ScaleResult(v.versionNo, factor.round(new MathContext(12)), servings, items, List.copyOf(v.steps),
                messages.text("message.scalePreview"));
    }
    private BigDecimal scaled(BigDecimal value, BigDecimal factor) {
        if (value == null) return null;
        BigDecimal result = value.multiply(factor).setScale(4, RoundingMode.HALF_UP).stripTrailingZeros();
        if (result.signum() == 0 || result.precision() - result.scale() > 12)
            throw AppException.badRequest("error.scaleRange");
        return result;
    }
}
