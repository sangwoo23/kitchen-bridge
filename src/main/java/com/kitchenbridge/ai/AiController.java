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
    public AiController(AiService ai, com.kitchenbridge.config.RequestGuard guard) { this.ai = ai; this.guard = guard; }
    @GetMapping("/api/features")
    public java.util.Map<String,Boolean> features(@AuthenticationPrincipal Jwt jwt) {
        return java.util.Map.of("ai", guard.allowsAi(jwt.getSubject()));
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
