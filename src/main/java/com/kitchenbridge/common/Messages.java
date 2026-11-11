package com.kitchenbridge.common;

import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Component;
import java.util.Locale;

@Component
public class Messages {
    private final MessageSource source;
    public Messages(MessageSource source) { this.source = source; }
    public Locale locale() { return supported(LocaleContextHolder.getLocale()); }
    public Locale supported(Locale locale) {
        if (locale == null) return Locale.KOREAN;
        return switch (locale.getLanguage()) {
            case "ja" -> Locale.JAPANESE;
            case "en" -> Locale.ENGLISH;
            default -> Locale.KOREAN;
        };
    }
    public String text(String code, Object... args) { return source.getMessage(code, args, locale()); }
    public String textFor(Locale locale, String code, Object... args) { return source.getMessage(code, args, supported(locale)); }
    public String languageName() {
        return switch (locale().getLanguage()) {
            case "ja" -> "Japanese";
            case "en" -> "English";
            default -> "Korean";
        };
    }
}
