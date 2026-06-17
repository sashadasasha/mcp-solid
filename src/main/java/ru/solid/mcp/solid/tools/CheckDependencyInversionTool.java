package ru.solid.mcp.solid.tools;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.solid.mcp.solid.analyzer.CodeAnalyzer;

/**
 * MCP-инструмент: проверка Dependency Inversion Principle (D).
 * Модули верхнего уровня не должны зависеть от модулей нижнего уровня.
 * Оба должны зависеть от абстракций.
 */
public class CheckDependencyInversionTool implements McpTool {

    private static final Logger log = LoggerFactory.getLogger(CheckDependencyInversionTool.class);

    private final CodeAnalyzer analyzer;
    private final ObjectMapper objectMapper;

    public CheckDependencyInversionTool(CodeAnalyzer analyzer, ObjectMapper objectMapper) {
        this.analyzer = analyzer;
        this.objectMapper = objectMapper;
    }

    @Override
    public String getName() {
        return "check_dependency_inversion";
    }

    @Override
    public JsonNode execute(JsonNode arguments) {
        log.info("Executing DIP check");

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
            .filter(v -> "DIP".equals(v.rule()))
            .toList();

        var result = objectMapper.createObjectNode();
        result.put("rule", "DIP — Dependency Inversion Principle");
        result.put("status", violations.isEmpty() ? "PASS" : "VIOLATIONS_FOUND");
        result.put("violations_count", violations.size());

        var violationsArray = result.putArray("violations");
        violations.forEach(v -> violationsArray.add(objectMapper.valueToTree(v)));

        if (violations.isEmpty()) {
            result.put("summary", "Нарушений DIP не обнаружено. Код зависит от абстракций.");
        } else {
            result.put("summary", "Обнаружено " + violations.size() + " потенциальных нарушений DIP.");
        }

        log.info("DIP check completed, violations: {}", violations.size());
        return result;
    }
}
