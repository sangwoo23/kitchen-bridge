package com.kitchenbridge.common;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
public class LanguageController {
    private final Messages messages;
    public LanguageController(Messages messages) { this.messages = messages; }
    public record Language(String code, String name) {}
    public record UiMessages(String language, Map<String, String> labels) {}
    private static final List<String> UI_KEYS = List.of(
        "app", "recipes", "recipe", "signup", "login", "logout", "email", "password", "displayName",
        "language", "korean", "japanese", "english", "save", "edit", "delete", "cancel", "search",
        "name", "category", "ingredient", "ingredients", "quantity", "unit", "note", "steps", "servings",
        "source", "extract", "youtube", "text", "versions", "original", "restore", "scale", "substitute",
        "translate", "preview", "noRecipes", "changeNote", "confirm", "unknown", "loading");
    @GetMapping("/api/languages")
    public List<Language> languages() {
        return List.of(new Language("ko", "한국어"), new Language("ja", "日本語"), new Language("en", "English"));
    }
    @GetMapping("/api/i18n")
    public UiMessages uiMessages() {
        Map<String, String> labels = new LinkedHashMap<>();
        for (String key : UI_KEYS) labels.put(key, messages.text("ui." + key));
        return new UiMessages(messages.locale().getLanguage(), labels);
    }
}
