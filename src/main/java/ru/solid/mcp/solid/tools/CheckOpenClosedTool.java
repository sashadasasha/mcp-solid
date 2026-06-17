package ru.solid.mcp.solid.tools;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.solid.mcp.solid.analyzer.CodeAnalyzer;

/**
 * MCP-инструмент: проверка Open/Closed Principle (O).
 * Класс открыт для расширения, но закрыт для модификации.
 */
public class CheckOpenClosedTool implements McpTool {

    private static final Logger log = LoggerFactory.getLogger(CheckOpenClosedTool.class);

    private final CodeAnalyzer analyzer;
    private final ObjectMapper objectMapper;

    public CheckOpenClosedTool(CodeAnalyzer analyzer, ObjectMapper objectMapper) {
        this.analyzer = analyzer;
        this.objectMapper = objectMapper;
    }

    @Override
    public String getName() {
        return "check_open_closed";
    }

    @Override
    public JsonNode execute(JsonNode arguments) {
        log.info("Executing OCP check");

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
            .filter(v -> "OCP".equals(v.rule()))
            .toList();

        var result = objectMapper.createObjectNode();
        result.put("rule", "OCP — Open/Closed Principle");
        result.put("status", violations.isEmpty() ? "PASS" : "VIOLATIONS_FOUND");
        result.put("violations_count", violations.size());

        var violationsArray = result.putArray("violations");
        violations.forEach(v -> violationsArray.add(objectMapper.valueToTree(v)));

        if (violations.isEmpty()) {
            result.put("summary", "Нарушений OCP не обнаружено. Код открыт для расширения.");
        } else {
            result.put("summary", "Обнаружено " + violations.size() + " потенциальных нарушений OCP.");
        }

        log.info("OCP check completed, violations: {}", violations.size());
        return result;
    }
}
