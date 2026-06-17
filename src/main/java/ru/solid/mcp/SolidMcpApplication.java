package ru.solid.mcp;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;

/**
 * Главный класс SOLID MCP-сервера.
 * <p>
 * Запускается в режиме STDIO (не веб-сервер) для интеграции с MCP-клиентами.
 * </p>
 */
@SpringBootApplication
public class SolidMcpApplication {

    private static final Logger log = LoggerFactory.getLogger(SolidMcpApplication.class);

    public static void main(String[] args) {
        log.info("Запуск SOLID MCP-сервера (STDIO transport)");

        new SpringApplicationBuilder(SolidMcpApplication.class)
            .web(WebApplicationType.NONE) // Отключаем веб-сервер
            .run(args);
    }
}