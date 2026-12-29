package com.kitchenbridge.recipe;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import static com.kitchenbridge.recipe.RecipeModels.*;

@RestController
@RequestMapping("/api/recipes")
@SecurityRequirement(name = "bearerAuth")
public class RecipeController {
    private final RecipeService service;
    public RecipeController(RecipeService service) { this.service = service; }
    private Long userId(Jwt jwt) { return Long.valueOf(jwt.getSubject()); }

    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    public RecipeView create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreateRequest request) { return service.create(userId(jwt), request); }
    @GetMapping
    public SearchResult search(@AuthenticationPrincipal Jwt jwt,
                               @RequestParam(required = false) String name, @RequestParam(required = false) String ingredient,
                               @RequestParam(required = false) String category, @RequestParam(defaultValue = "0") int page,
                               @RequestParam(defaultValue = "20") int size) {
        return service.search(userId(jwt), name, ingredient, category, page, size);
    }
    @GetMapping("/{id}")
    public RecipeView get(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) { return service.get(userId(jwt), id); }
    @PutMapping("/{id}")
    public RecipeView update(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id, @Valid @RequestBody UpdateRequest request) { return service.update(userId(jwt), id, request); }
    @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id, @RequestParam(required = false) Integer expectedVersionNo) { service.delete(userId(jwt), id, expectedVersionNo); }
    @GetMapping("/{id}/versions")
    public List<VersionView> history(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) { return service.history(userId(jwt), id); }
    @GetMapping("/{id}/versions/{versionNo}")
    public RecipeView getVersion(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id, @PathVariable int versionNo) { return service.getVersion(userId(jwt), id, versionNo); }
    @PostMapping("/{id}/versions/{versionNo}/restore")
    public RecipeView restore(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id, @PathVariable int versionNo, @Valid @RequestBody RestoreRequest request) { return service.restore(userId(jwt), id, versionNo, request); }
    @PostMapping("/{id}/scale")
    public ScaleResult scale(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id, @Valid @RequestBody ScaleRequest request) { return service.scale(userId(jwt), id, request); }
}
