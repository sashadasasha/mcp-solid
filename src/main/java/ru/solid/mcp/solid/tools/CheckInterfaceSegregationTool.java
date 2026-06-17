package ru.solid.mcp.solid.tools;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.solid.mcp.solid.analyzer.CodeAnalyzer;

/**
 * MCP-инструмент: проверка Interface Segregation Principle (I).
 * Клиенты не должны зависеть от методов, которые не используют.
 */
public class CheckInterfaceSegregationTool implements McpTool {

    private static final Logger log = LoggerFactory.getLogger(CheckInterfaceSegregationTool.class);

    private final CodeAnalyzer analyzer;
    private final ObjectMapper objectMapper;

    public CheckInterfaceSegregationTool(CodeAnalyzer analyzer, ObjectMapper objectMapper) {
        this.analyzer = analyzer;
        this.objectMapper = objectMapper;
    }

    @Override
    public String getName() {
        return "check_interface_segregation";
    }

    @Override
    public JsonNode execute(JsonNode arguments) {
        log.info("Executing ISP check");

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
            .filter(v -> "ISP".equals(v.rule()))
            .toList();

        var result = objectMapper.createObjectNode();
        result.put("rule", "ISP — Interface Segregation Principle");
        result.put("status", violations.isEmpty() ? "PASS" : "VIOLATIONS_FOUND");
        result.put("violations_count", violations.size());

        var violationsArray = result.putArray("violations");
        violations.forEach(v -> violationsArray.add(objectMapper.valueToTree(v)));

        if (violations.isEmpty()) {
            result.put("summary", "Нарушений ISP не обнаружено. Интерфейсы правильно разделены.");
        } else {
            result.put("summary", "Обнаружено " + violations.size() + " потенциальных нарушений ISP.");
        }

        log.info("ISP check completed, violations: {}", violations.size());
        return result;
    }
}
