package ru.solid.mcp.solid.model;

import java.util.Map;

/**
 * Запрос на анализ кода на соответствие принципам SOLID.
 */
public record SolidAnalysisRequest(
    String sourceCode,             // Исходный код для анализа
    String language,               // Язык программирования (по умолчанию "java")
    String className,              // Имя анализируемого класса (опционально)
    Map<String, Object> options    // Дополнительные опции анализа
) {
    public SolidAnalysisRequest {
        if (language == null || language.isBlank()) {
            language = "java";
        }
        if (options == null) {
            options = Map.of();
        }
    }
}