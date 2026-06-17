package ru.solid.mcp.transport;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import ru.solid.mcp.solid.tools.McpTool;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * MCP-сервер с собственным STDIO-транспортом.
 * Реализует протокол Model Context Protocol поверх STDIO.
 * Использует Spring-бины для диспетчеризации инструментов.
 */
@Component
public class McpServerRunner implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(McpServerRunner.class);

    private static final String SERVER_NAME = "solid-mcp";
    private static final String SERVER_VERSION = "1.0.0";

    private final ObjectMapper jsonMapper;
    private final Map<String, McpTool> tools;
    private volatile boolean running = true;

    public McpServerRunner(ObjectMapper jsonMapper, List<McpTool> toolBeans) {
        this.jsonMapper = jsonMapper;
        this.tools = toolBeans.stream()
            .collect(Collectors.toMap(McpTool::getName, t -> t));
    }

    @Override
    public void run(String... args) throws Exception {
        log.info("=== Запуск SOLID MCP-сервера (собственный STDIO транспорт) ===");
        log.info("Зарегистрировано инструментов: {}", tools.size());

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(System.in, StandardCharsets.UTF_8))) {

            String line;
            while (running && (line = reader.readLine()) != null) {
                processRequest(line.trim());
            }
        }

        log.info("MCP-сервер завершил работу (STDIN закрыт)");
    }

    private void processRequest(String line) {
        if (line.isEmpty()) return;

        try {
            JsonNode request = jsonMapper.readTree(line);
            String method = request.has("method") ? request.get("method").asText() : "";
            JsonNode params = request.has("params") ? request.get("params") : jsonMapper.createObjectNode();
            String id = request.has("id") ? request.get("id").asText() : null;

            log.debug("Получен запрос: method={}, id={}", method, id);

            switch (method) {
                case "initialize" -> handleInitialize(id, params);
                case "tools/list" -> handleListTools(id);
                case "tools/call" -> handleCallTool(id, params);
                case "shutdown" -> handleShutdown(id);
                default -> sendError(id, -32601, "Метод не найден: " + method);
            }

        } catch (Exception e) {
            log.error("Ошибка обработки запроса: {}", e.getMessage());
            sendError(null, -32700, "Ошибка парсинга JSON-RPC");
        }
    }

    private void handleInitialize(String id, JsonNode params) {
        log.info("Инициализация MCP-соединения");
        try {
            ObjectNode result = jsonMapper.createObjectNode();
            result.putObject("protocolVersion")
                .put("major", 2024).put("minor", 11).put("patch", 0);
            result.putObject("serverInfo")
                .put("name", SERVER_NAME)
                .put("version", SERVER_VERSION);
            result.putObject("capabilities")
                .putObject("tools")
                .put("listChanged", true);

            sendResponse(id, result);
            log.info("MCP-сервер инициализирован: {} v{}", SERVER_NAME, SERVER_VERSION);
        } catch (Exception e) {
            log.error("Ошибка инициализации", e);
            sendError(id, -32603, "Внутренняя ошибка инициализации");
        }
    }

    private void handleListTools(String id) {
        ObjectNode result = jsonMapper.createObjectNode();
        ArrayNode toolsArray = result.putArray("tools");

        for (McpTool tool : tools.values()) {
            addToolToList(toolsArray, tool.getName(), getDescriptionForTool(tool.getName()));
        }

        sendResponse(id, result);
        log.debug("Отправлен список из {} инструментов", tools.size());
    }

    private void addToolToList(ArrayNode toolsArray, String name, String description) {
        ObjectNode toolNode = toolsArray.addObject();
        toolNode.put("name", name);
        toolNode.put("description", description);

        ObjectNode schema = toolNode.putObject("inputSchema");
        schema.put("type", "object");
        var props = schema.putObject("properties");
        props.putObject("sourceCode")
            .put("type", "string")
            .put("description", "Исходный код для анализа");
        props.putObject("className")
            .put("type", "string")
            .put("description", "Имя класса (опционально)");
        schema.putArray("required").add("sourceCode");
    }

    private void handleCallTool(String id, JsonNode params) {
        String toolName = params.has("name") ? params.get("name").asText() : "";
        JsonNode arguments = params.has("arguments") ? params.get("arguments") : jsonMapper.createObjectNode();

        log.info("Вызов инструмента: {}", toolName);

        McpTool tool = tools.get(toolName);
        if (tool == null) {
            sendError(id, -32602, "Инструмент не найден: " + toolName);
            return;
        }

        try {
            JsonNode result = tool.execute(arguments);

            ObjectNode response = jsonMapper.createObjectNode();
            ArrayNode contentArray = response.putArray("content");
            ObjectNode contentItem = contentArray.addObject();
            contentItem.put("type", "text");
            contentItem.put("text", result.toPrettyString());
            response.put("isError", false);
            sendResponse(id, response);
            log.info("Инструмент '{}' выполнен успешно", toolName);

        } catch (Exception e) {
            log.error("Ошибка выполнения инструмента '{}': {}", toolName, e.getMessage(), e);
            ObjectNode errorResponse = jsonMapper.createObjectNode();
            ArrayNode contentArray = errorResponse.putArray("content");
            ObjectNode contentItem = contentArray.addObject();
            contentItem.put("type", "text");
            contentItem.put("text", "Ошибка: " + e.getMessage());
            errorResponse.put("isError", true);
            sendResponse(id, errorResponse);
        }
    }

    private String getDescriptionForTool(String name) {
        return switch (name) {
            case "check_single_responsibility" ->
                "Проверка Single Responsibility Principle (S) — класс должен иметь только одну причину для изменения";
            case "check_open_closed" ->
                "Проверка Open/Closed Principle (O) — классы открыты для расширения, но закрыты для модификации";
            case "check_liskov_substitution" ->
                "Проверка Liskov Substitution Principle (L) — подтипы должны быть взаимозаменяемы с базовым типом";
            case "check_interface_segregation" ->
                "Проверка Interface Segregation Principle (I) — клиенты не должны зависеть от неиспользуемых методов";
            case "check_dependency_inversion" ->
                "Проверка Dependency Inversion Principle (D) — зависеть от абстракций, а не от конкретных реализаций";
            case "analyze_code_solid" ->
                "Комплексный анализ кода на все принципы SOLID с общей оценкой";
            default -> "SOLID-анализ кода";
        };
    }

    private void handleShutdown(String id) {
        log.info("Получен запрос на завершение работы");
        sendResponse(id, jsonMapper.createObjectNode());
        running = false;
    }

    private void sendResponse(String id, JsonNode result) {
        try {
            ObjectNode response = jsonMapper.createObjectNode();
            response.put("jsonrpc", "2.0");
            response.set("result", result);
            if (id != null) response.put("id", id);

            System.out.println(jsonMapper.writeValueAsString(response));
            System.out.flush();
        } catch (Exception e) {
            log.error("Ошибка отправки ответа: {}", e.getMessage());
        }
    }

    private void sendError(String id, int code, String message) {
        try {
            ObjectNode error = jsonMapper.createObjectNode();
            error.put("jsonrpc", "2.0");
            var err = error.putObject("error");
            err.put("code", code);
            err.put("message", message);
            if (id != null) error.put("id", id);

            System.out.println(jsonMapper.writeValueAsString(error));
            System.out.flush();
        } catch (Exception e) {
            log.error("Ошибка отправки ошибки: {}", e.getMessage());
        }
    }

    @PreDestroy
    public void shutdown() {
        log.info("Завершение работы SOLID MCP-сервера...");
        running = false;
    }
}
