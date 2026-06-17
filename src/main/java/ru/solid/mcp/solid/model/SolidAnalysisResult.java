package ru.solid.mcp.solid.model;

import java.util.List;

/**
 * Результат анализа кода на соответствие принципам SOLID.
 */
public record SolidAnalysisResult(
    String summary,                  // Краткое резюме анализа
    int totalViolations,             // Общее количество нарушений
    List<SolidViolation> violations, // Список нарушений
    double score,                    // Общая оценка соответствия SOLID (0.0 - 100.0)
    List<String> recommendations     // Рекомендации по улучшению
) {}