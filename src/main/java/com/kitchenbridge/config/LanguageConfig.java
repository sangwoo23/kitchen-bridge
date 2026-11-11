package com.kitchenbridge.config;

import com.kitchenbridge.common.Messages;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.media.StringSchema;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.i18n.AcceptHeaderLocaleResolver;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.Locale;

@Configuration
public class LanguageConfig {
    @Bean
    LocaleResolver localeResolver() {
        var resolver = new AcceptHeaderLocaleResolver();
        resolver.setDefaultLocale(Locale.KOREAN);
        resolver.setSupportedLocales(List.of(Locale.KOREAN, Locale.JAPANESE, Locale.ENGLISH));
        return resolver;
    }
    @Bean
    OpenApiCustomizer languageHeader() {
        return api -> api.getPaths().forEach((path, item) -> {
            if (path.startsWith("/api/")) item.readOperations().forEach(operation ->
                operation.addParametersItem(new Parameter().in("header").name("Accept-Language").required(false)
                    .description("Language: ko (default), ja or en. Saved recipe text is not automatically translated.")
                    .schema(new StringSchema()._enum(List.of("ko", "ja", "en"))._default("ko"))));
        });
    }
    @Bean
    WebMvcConfigurer languageResponseHeader(Messages messages) {
        return new WebMvcConfigurer() {
            @Override public void addInterceptors(InterceptorRegistry registry) {
                registry.addInterceptor(new HandlerInterceptor() {
                    @Override public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
                        response.setHeader("Content-Language", messages.locale().getLanguage());
                        return true;
                    }
                }).addPathPatterns("/api/**");
            }
        };
    }
}
