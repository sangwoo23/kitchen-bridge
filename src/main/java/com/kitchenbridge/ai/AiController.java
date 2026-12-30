package com.kitchenbridge.ai;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import static com.kitchenbridge.ai.AiService.*;

@RestController
@SecurityRequirement(name = "bearerAuth")
public class AiController {
    private final AiService ai;
    private final com.kitchenbridge.config.RequestGuard guard;
    private final AiCallBudget budget;
    private final GeminiVideoClient video;
    public AiController(AiService ai, com.kitchenbridge.config.RequestGuard guard, AiCallBudget budget, GeminiVideoClient video) {
        this.ai = ai;
        this.guard = guard;
        this.budget = budget;
        this.video = video;
    }
    public record Features(boolean ai, boolean youtube, boolean allowed, int remaining, boolean video) {}
    @GetMapping("/api/features")
    public Features features(@AuthenticationPrincipal Jwt jwt) {
        boolean allowed = guard.allowsAi(jwt.getSubject());
        if (!allowed) return new Features(false, false, false, 0, false);
        return new Features(ai.textReady(), ai.youtubeReady(), true, budget.remaining(), video.ready());
    }
    @PostMapping("/api/extractions/video")
    public ExtractionPreview video(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody YoutubeRequest request) {
        guard.checkAi(jwt);
        return video.extract(request.url());
    }
    @PostMapping("/api/extractions/text")
    public ExtractionPreview text(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody TextRequest request) { guard.checkAi(jwt); return ai.text(request.text()); }
    @PostMapping("/api/extractions/youtube")
    public ExtractionPreview youtube(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody YoutubeRequest request) { guard.checkAi(jwt); return ai.youtube(request.url()); }
    @PostMapping("/api/recipes/{id}/substitutions")
    public SuggestionPreview suggestions(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                         @Valid @RequestBody SuggestRequest request) {
        guard.checkAi(jwt);
        return ai.suggest(Long.valueOf(jwt.getSubject()), id, request);
    }
    @PostMapping("/api/recipes/{id}/translations")
    public TranslationPreview translation(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        guard.checkAi(jwt);
        return ai.translate(Long.valueOf(jwt.getSubject()), id);
    }
}
