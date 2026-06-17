package ru.solid.mcp.solid.model;

/**
 * Нарушение одного из принципов SOLID.
 */
public record SolidViolation(
    String rule,            // Название правила: "SRP", "OCP", "LSP", "ISP", "DIP"
    String severity,        // "CRITICAL", "MAJOR", "MINOR", "INFO"
    String message,         // Описание нарушения
    String location,        // Указание на класс/метод (опционально)
    String suggestion       // Предложение по исправлению
) {}