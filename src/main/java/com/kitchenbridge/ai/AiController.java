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
    public AiController(AiService ai) { this.ai = ai; }
    @PostMapping("/api/extractions/text")
    public ExtractionPreview text(@Valid @RequestBody TextRequest request) { return ai.text(request.text()); }
    @PostMapping("/api/extractions/youtube")
    public ExtractionPreview youtube(@Valid @RequestBody YoutubeRequest request) { return ai.youtube(request.url()); }
    @PostMapping("/api/recipes/{id}/substitutions")
    public SuggestionPreview suggestions(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                         @Valid @RequestBody SuggestRequest request) {
        return ai.suggest(Long.valueOf(jwt.getSubject()), id, request);
    }
    @PostMapping("/api/recipes/{id}/translations")
    public TranslationPreview translation(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return ai.translate(Long.valueOf(jwt.getSubject()), id);
    }
}
