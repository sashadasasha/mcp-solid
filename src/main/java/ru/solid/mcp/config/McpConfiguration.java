package ru.solid.mcp.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import ru.solid.mcp.solid.analyzer.CodeAnalyzer;
import ru.solid.mcp.solid.analyzer.JavaCodeAnalyzer;
import ru.solid.mcp.solid.tools.*;

/**
 * Конфигурация MCP-сервера.
 * Регистрирует все SOLID-инструменты как бины Spring,
 * настраивает транспорт и подключает сервер.
 */
@Configuration
public class McpConfiguration {

    private static final Logger log = LoggerFactory.getLogger(McpConfiguration.class);

    @Bean
    public CodeAnalyzer codeAnalyzer() {
        return new JavaCodeAnalyzer();
    }

    @Bean
    public ObjectMapper objectMapper() {
        return new ObjectMapper();
    }

    @Bean
    public McpTool checkSingleResponsibilityTool(CodeAnalyzer analyzer, ObjectMapper mapper) {
        return new CheckSingleResponsibilityTool(analyzer, mapper);
    }

    @Bean
    public McpTool checkOpenClosedTool(CodeAnalyzer analyzer, ObjectMapper mapper) {
        return new CheckOpenClosedTool(analyzer, mapper);
    }

    @Bean
    public McpTool checkLiskovSubstitutionTool(CodeAnalyzer analyzer, ObjectMapper mapper) {
        return new CheckLiskovSubstitutionTool(analyzer, mapper);
    }

    @Bean
    public McpTool checkInterfaceSegregationTool(CodeAnalyzer analyzer, ObjectMapper mapper) {
        return new CheckInterfaceSegregationTool(analyzer, mapper);
    }

    @Bean
    public McpTool checkDependencyInversionTool(CodeAnalyzer analyzer, ObjectMapper mapper) {
        return new CheckDependencyInversionTool(analyzer, mapper);
    }

    @Bean
    public McpTool solidAnalysisTool(CodeAnalyzer analyzer, ObjectMapper mapper) {
        return new SolidAnalysisTool(analyzer, mapper);
    }
}
