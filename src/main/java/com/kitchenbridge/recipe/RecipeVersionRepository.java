package com.kitchenbridge.recipe;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface RecipeVersionRepository extends JpaRepository<RecipeVersion, Long> {
    Optional<RecipeVersion> findByRecipeIdAndVersionNo(Long recipeId, int versionNo);
    List<RecipeVersion> findByRecipeIdOrderByVersionNoDesc(Long recipeId);
}
