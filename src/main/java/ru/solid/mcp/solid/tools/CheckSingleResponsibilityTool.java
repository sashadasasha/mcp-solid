package ru.solid.mcp.solid.tools;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.solid.mcp.solid.analyzer.CodeAnalyzer;

/**
 * MCP-инструмент: проверка Single Responsibility Principle (S).
 * Класс должен иметь только одну причину для изменения.
 */
public class CheckSingleResponsibilityTool implements McpTool {

    private static final Logger log = LoggerFactory.getLogger(CheckSingleResponsibilityTool.class);

    private final CodeAnalyzer analyzer;
    private final ObjectMapper objectMapper;

    public CheckSingleResponsibilityTool(CodeAnalyzer analyzer, ObjectMapper objectMapper) {
        this.analyzer = analyzer;
        this.objectMapper = objectMapper;
    }

    @Override
    public String getName() {
        return "check_single_responsibility";
    }

    @Override
    public JsonNode execute(JsonNode arguments) {
        log.info("Executing SRP check");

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
            .filter(v -> "SRP".equals(v.rule()))
            .toList();

        var result = objectMapper.createObjectNode();
        result.put("rule", "SRP — Single Responsibility Principle");
        result.put("status", violations.isEmpty() ? "PASS" : "VIOLATIONS_FOUND");
        result.put("violations_count", violations.size());

        var violationsArray = result.putArray("violations");
        violations.forEach(v -> violationsArray.add(objectMapper.valueToTree(v)));

        if (violations.isEmpty()) {
            result.put("summary", "Нарушений SRP не обнаружено. Класс имеет единую ответственность.");
        } else {
            result.put("summary", "Обнаружено " + violations.size() + " потенциальных нарушений SRP.");
        }

        log.info("SRP check completed, violations: {}", violations.size());
        return result;
    }
}
