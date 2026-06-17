package ru.solid.mcp.solid.analyzer;

import ru.solid.mcp.solid.model.SolidViolation;
import java.util.List;

/**
 * Интерфейс для анализаторов Java-кода на соответствие принципам SOLID.
 */
public interface CodeAnalyzer {

    /**
     * Анализирует исходный код на предмет возможных нарушений указанного SOLID-принципа.
     *
     * @param sourceCode исходный код
     * @param className имя класса (опционально)
     * @return список нарушений
     */
    List<SolidViolation> analyze(String sourceCode, String className);
}