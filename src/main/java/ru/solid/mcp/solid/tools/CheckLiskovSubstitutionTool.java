package ru.solid.mcp.solid.tools;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.solid.mcp.solid.analyzer.CodeAnalyzer;

/**
 * MCP-инструмент: проверка Liskov Substitution Principle (L).
 * Подтипы должны быть взаимозаменяемы с базовым типом.
 */
public class CheckLiskovSubstitutionTool implements McpTool {

    private static final Logger log = LoggerFactory.getLogger(CheckLiskovSubstitutionTool.class);

    private final CodeAnalyzer analyzer;
    private final ObjectMapper objectMapper;

    public CheckLiskovSubstitutionTool(CodeAnalyzer analyzer, ObjectMapper objectMapper) {
        this.analyzer = analyzer;
        this.objectMapper = objectMapper;
    }

    @Override
    public String getName() {
        return "check_liskov_substitution";
    }

    @Override
    public JsonNode execute(JsonNode arguments) {
        log.info("Executing LSP check");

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

        var violations = analyzer.analyze(sourceCode, className)
            .stream()
            .filter(v -> "LSP".equals(v.rule()))
            .toList();

        var result = objectMapper.createObjectNode();
        result.put("rule", "LSP — Liskov Substitution Principle");
        result.put("status", violations.isEmpty() ? "PASS" : "VIOLATIONS_FOUND");
        result.put("violations_count", violations.size());

        var violationsArray = result.putArray("violations");
        violations.forEach(v -> violationsArray.add(objectMapper.valueToTree(v)));

        if (violations.isEmpty()) {
            result.put("summary", "Нарушений LSP не обнаружено. Подтипы корректно взаимозаменяемы.");
        } else {
            result.put("summary", "Обнаружено " + violations.size() + " потенциальных нарушений LSP.");
        }

        log.info("LSP check completed, violations: {}", violations.size());
        return result;
    }
}
