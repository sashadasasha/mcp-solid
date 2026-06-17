package ru.solid.mcp.solid.tools;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.solid.mcp.solid.analyzer.CodeAnalyzer;
import ru.solid.mcp.solid.model.SolidAnalysisResult;
import ru.solid.mcp.solid.model.SolidViolation;

import java.util.List;

/**
 * Универсальный MCP-инструмент для анализа кода на все принципы SOLID.
 * Выдаёт общий отчёт с оценкой соответствия.
 */
public class SolidAnalysisTool implements McpTool {

    private static final Logger log = LoggerFactory.getLogger(SolidAnalysisTool.class);

    private final CodeAnalyzer analyzer;
    private final ObjectMapper objectMapper;

    public SolidAnalysisTool(CodeAnalyzer analyzer, ObjectMapper objectMapper) {
        this.analyzer = analyzer;
        this.objectMapper = objectMapper;
    }

    @Override
    public String getName() {
        return "analyze_code_solid";
    }

    @Override
    public JsonNode execute(JsonNode arguments) {
        log.info("Executing full SOLID analysis");

        String sourceCode = arguments.has("sourceCode")
            ? arguments.get("sourceCode").asText()
            : "";

        if (sourceCode.isBlank()) {
            return objectMapper.createObjectNode()
                .put("error", "Параметр 'sourceCode' обязателен");
        }

        String className = arguments.has("className")
            ? arguments.get("className").asText()
            : null;

        var violations = analyzer.analyze(sourceCode, className);

        // Считаем оценку: взвешенная с затуханием
        double score = computeWeightedScore(violations);
        var recommendations = buildRecommendations(violations);

        var result = new SolidAnalysisResult(
            "Анализ SOLID для " + (className != null ? className : "переданного кода"),
            violations.size(),
            violations,
            score,
            recommendations
        );

        var jsonResult = objectMapper.createObjectNode();

        jsonResult.put("summary", result.summary());
        jsonResult.put("total_violations", result.totalViolations());
        jsonResult.put("score", result.score());
        jsonResult.put("score_grade", scoreToGrade(result.score()));

        var violationsArray = jsonResult.putArray("violations");
        for (var v : result.violations()) {
            violationsArray.add(objectMapper.valueToTree(v));
        }

        var recArray = jsonResult.putArray("recommendations");
        for (var r : result.recommendations()) {
            recArray.add(r);
        }

        log.info("Full SOLID analysis completed. Score: {}. Violations: {}",
            result.score(), result.totalViolations());

        return jsonResult;
    }

    /**
     * Взвешенная оценка с нелинейным затуханием для повторных нарушений того же типа.
     * CRITICAL: −30, MAJOR: −15, MINOR: −5, INFO: 0.
     * Каждое последующее нарушение того же severity умножается на 0.7.
     */
    public static double computeWeightedScore(List<SolidViolation> violations) {
        if (violations.isEmpty()) return 100.0;

        double penalty = 0.0;
        int critCount = 0, majorCount = 0, minorCount = 0;

        for (var v : violations) {
            penalty += switch (v.severity()) {
                case "CRITICAL" -> 30.0 * Math.pow(0.7, critCount++);
                case "MAJOR"    -> 15.0 * Math.pow(0.7, majorCount++);
                case "MINOR"    -> 5.0 * Math.pow(0.7, minorCount++);
                default         -> 0.0;
            };
        }

        return Math.max(0, Math.round((100.0 - penalty) * 10.0) / 10.0);
    }

    static String scoreToGrade(double score) {
        if (score >= 90) return "A (Отлично)";
        if (score >= 75) return "B (Хорошо)";
        if (score >= 50) return "C (Удовлетворительно)";
        return "D (Нуждается в улучшении)";
    }

    private List<String> buildRecommendations(List<SolidViolation> violations) {
        return violations.stream()
            .map(SolidViolation::suggestion)
            .distinct()
            .toList();
    }
}
