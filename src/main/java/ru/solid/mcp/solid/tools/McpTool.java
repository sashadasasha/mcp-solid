package ru.solid.mcp.solid.tools;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * Общий интерфейс для всех MCP-инструментов SOLID-анализа.
 */
public interface McpTool {

    /**
     * Уникальное имя инструмента для вызова через MCP-протокол.
     */
    String getName();

    /**
     * Выполнить инструмент с переданными аргументами.
     *
     * @param arguments JSON-объект с аргументами (sourceCode, className)
     * @return JSON-узел с результатом анализа
     */
    JsonNode execute(JsonNode arguments);
}
