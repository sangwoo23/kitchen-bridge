package com.kitchenbridge.ai;

import com.kitchenbridge.config.RequestGuard;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/pantry")
public class PantryController {
    private final PantryStore store;
    private final PantrySuggestions recommendations;
    private final RequestGuard guard;
    public PantryController(PantryStore store, PantrySuggestions recommendations, RequestGuard guard) {
        this.store = store; this.recommendations = recommendations; this.guard = guard;
    }
    private long owner(Jwt jwt) { return Long.parseLong(jwt.getSubject()); }
    @GetMapping
    public List<PantryStore.Stock> list(@AuthenticationPrincipal Jwt jwt) {
        return store.list(owner(jwt));
    }
    @PutMapping
    public PantryStore.Stock put(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PantryStore.Input input) {
        return store.put(owner(jwt), input);
    }
    @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
        store.remove(owner(jwt), id);
    }
    @PostMapping("/suggestions")
    public List<PantrySuggestions.Choice> suggest(@AuthenticationPrincipal Jwt jwt,
                                               @Valid @RequestBody PantrySuggestions.Dish input) {
        guard.checkAi(jwt);
        return recommendations.suggest(input, store.list(owner(jwt)));
    }
}
