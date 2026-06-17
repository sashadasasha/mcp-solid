package ru.solid.mcp.solid.analyzer;

import org.junit.jupiter.api.Test;
import ru.solid.mcp.solid.model.SolidViolation;
import ru.solid.mcp.solid.tools.SolidAnalysisTool;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Тесты для JavaCodeAnalyzer на основе AST (JavaParser).
 */
class JavaCodeAnalyzerTest {

    private final CodeAnalyzer analyzer = new JavaCodeAnalyzer();

    // ========= Парсинг =========

    @Test
    void invalidCodeReturnsParseError() {
        String code = "this is not java";
        var violations = analyzer.analyze(code, null);
        assertFalse(violations.isEmpty());
        assertEquals("PARSE", violations.get(0).rule());
    }

    @Test
    void emptyCodeThrows() {
        assertThrows(NullPointerException.class, () -> analyzer.analyze(null, "A"));
    }

    // ========= SRP =========

    @Test
    void srpCleanClassPasses() {
        String code = """
            package example;
            public class Calculator {
                private final int factor;
                public Calculator(int factor) { this.factor = factor; }
                public int add(int a, int b) { return a + b; }
                public int multiply(int a, int b) { return a * b; }
            }
            """;
        var violations = filterByRule(analyzer.analyze(code, null), "SRP");
        assertTrue(violations.isEmpty(), "Чистый класс не должен иметь SRP-нарушений");
    }

    @Test
    void srpDetectsTooManyFields() {
        StringBuilder sb = new StringBuilder("package example;\npublic class FatClass {\n");
        for (int i = 0; i < 12; i++) {
            sb.append("    private int field").append(i).append(";\n");
        }
        sb.append("}\n");

        var violations = filterByRule(analyzer.analyze(sb.toString(), null), "SRP");
        assertFalse(violations.isEmpty());
        assertTrue(violations.stream().anyMatch(v -> v.message().contains("12 полей")));
    }

    @Test
    void srpDetectsHighComplexity() {
        String code = """
            package example;
            public class ComplexMethods {
                public int lotsOfBranches(int a, int b, int c, int d, int e, int f, int g, int h) {
                    int result = 0;
                    if (a > 0) { result++; }
                    if (b > 0) { result++; }
                    if (c > 0) { result++; }
                    if (d > 0) { result++; }
                    if (e > 0) { result++; }
                    if (f > 0) { result++; }
                    if (g > 0) { result++; }
                    if (h > 0) { result++; }
                    if (a > b) { result++; }
                    if (c > d) { result++; }
                    if (e > f) { result++; }
                    for (int i = 0; i < 10; i++) { result += i; }
                    while (result > 0) { result--; }
                    try { result++; } catch (Exception ex) { result--; }
                    result = a > 0 ? result : result + 1;
                    return result;
                }
            }
            """;
        var violations = filterByRule(analyzer.analyze(code, null), "SRP");
        assertTrue(violations.stream().anyMatch(v -> v.severity().equals("MINOR")),
            "Высокая цикломатическая сложность должна быть MINOR-нарушением");
    }

    // ========= OCP =========

    @Test
    void ocpCleanCodePasses() {
        String code = """
            package example;
            public interface Shape {
                double area();
            }
            class Circle implements Shape {
                private final double r;
                Circle(double r) { this.r = r; }
                public double area() { return Math.PI * r * r; }
            }
            """;
        var violations = filterByRule(analyzer.analyze(code, null), "OCP");
        assertTrue(violations.isEmpty(), "Полиморфный код не должен иметь OCP-нарушений");
    }

    @Test
    void ocpDetectsInstanceOf() {
        String code = """
            package example;
            public class AreaCalculator {
                public double calculateArea(Object shape) {
                    if (shape instanceof Circle) {
                        return ((Circle) shape).area();
                    } else if (shape instanceof Square) {
                        return ((Square) shape).area();
                    }
                    return 0;
                }
            }
            """;
        var violations = filterByRule(analyzer.analyze(code, null), "OCP");
        assertFalse(violations.isEmpty(), "instanceof-проверки должны обнаруживаться");
    }

    // ========= LSP =========

    @Test
    void lspDetectsUnsupportedOperation() {
        String code = """
            package example;
            import java.util.*;
            public class UnmodifiableList<E> extends AbstractList<E> {
                private final List<E> delegate;
                public UnmodifiableList(List<E> delegate) { this.delegate = delegate; }
                public E get(int index) { return delegate.get(index); }
                public int size() { return delegate.size(); }
                public E remove(int index) { throw new UnsupportedOperationException("read-only"); }
            }
            """;
        var violations = filterByRule(analyzer.analyze(code, null), "LSP");
        assertFalse(violations.isEmpty(), "UnsupportedOperationException — нарушение LSP");
    }

    @Test
    void lspDetectsNullReturn() {
        String code = """
            package example;
            public class UserService {
                public String findUserName(Long id) {
                    if (id == null || id < 0) return null;
                    return "User" + id;
                }
            }
            """;
        var violations = filterByRule(analyzer.analyze(code, null), "LSP");
        assertFalse(violations.isEmpty(), "return null в non-void методе — потенциальное LSP");
    }

    @Test
    void lspDetectsEmptyMethodStub() {
        String code = """
            package example;
            public class Child extends Parent {
                @Override
                public void doSomething() {
                    // empty stub
                }
            }
            class Parent {
                public void doSomething() { System.out.println("ok"); }
            }
            """;
        var violations = filterByRule(analyzer.analyze(code, null), "LSP");
        assertFalse(violations.isEmpty(), "Пустой метод-заглушка — потенциальное LSP");
    }

    // ========= ISP =========

    @Test
    void ispCleanInterfacePasses() {
        String code = """
            package example;
            public interface Runnable {
                void run();
            }
            """;
        var violations = filterByRule(analyzer.analyze(code, null), "ISP");
        assertTrue(violations.isEmpty(), "Интерфейс с 1 методом не нарушает ISP");
    }

    @Test
    void ispDetectsFatInterface() {
        String code = """
            package example;
            public interface FatInterface {
                void doA(); void doB(); void doC();
                void doD(); void doE(); void doF();
                void doG(); void doH();
            }
            """;
        var violations = filterByRule(analyzer.analyze(code, null), "ISP");
        assertFalse(violations.isEmpty(), "Интерфейс с 8 методами должен обнаруживаться");
    }

    // ========= DIP =========

    @Test
    void dipCleanCodePasses() {
        String code = """
            package example;
            import java.util.List;
            public class GoodService {
                private final List<String> items;
                public GoodService(List<String> items) { this.items = items; }
            }
            """;
        var violations = filterByRule(analyzer.analyze(code, null), "DIP");
        assertTrue(violations.isEmpty(), "Абстрактные типы (List) не нарушают DIP");
    }

    @Test
    void dipDetectsConcreteField() {
        String code = """
            package example;
            import java.util.ArrayList;
            public class BadService {
                private ArrayList<String> items;
                public BadService() { this.items = new ArrayList<>(); }
            }
            """;
        var violations = filterByRule(analyzer.analyze(code, null), "DIP");
        assertFalse(violations.isEmpty(), "Поле с ArrayList — нарушение DIP");
    }

    @Test
    void dipAllowsLocalArrayList() {
        String code = """
            package example;
            import java.util.ArrayList;
            import java.util.List;
            public class LocalListService {
                public List<String> getNames() {
                    var names = new ArrayList<String>();
                    names.add("Alice");
                    return names;
                }
            }
            """;
        var violations = filterByRule(analyzer.analyze(code, null), "DIP");
        // Локальная переменная в методе — это MINOR, а не MAJOR
        var majors = violations.stream().filter(v -> "MAJOR".equals(v.severity())).toList();
        assertTrue(majors.isEmpty(), "Локальный ArrayList не должен быть MAJOR-нарушением");
    }

    // ========= Weighted scoring =========

    @Test
    void weightedScoreCleanCode() {
        double score = SolidAnalysisTool.computeWeightedScore(List.of());
        assertEquals(100.0, score);
    }

    @Test
    void weightedScoreOneMajor() {
        var violations = List.of(new SolidViolation("SRP", "MAJOR", "test", null, "fix"));
        double score = SolidAnalysisTool.computeWeightedScore(violations);
        assertEquals(85.0, score);
    }

    @Test
    void weightedScoreMultiplePenaltiesDecay() {
        var violations = List.of(
            new SolidViolation("OCP", "MAJOR", "test", null, "fix"),
            new SolidViolation("OCP", "MAJOR", "test", null, "fix"),
            new SolidViolation("OCP", "MAJOR", "test", null, "fix")
        );
        double score = SolidAnalysisTool.computeWeightedScore(violations);
        // 15 + 15*0.7 + 15*0.49 = 15 + 10.5 + 7.35 = 32.85
        assertEquals(67.2, score, 0.01);
    }

    @Test
    void weightedScoreCriticalPlusMinor() {
        var violations = List.of(
            new SolidViolation("LSP", "CRITICAL", "test", null, "fix"),
            new SolidViolation("SRP", "MINOR", "test", null, "fix")
        );
        double score = SolidAnalysisTool.computeWeightedScore(violations);
        assertEquals(65.0, score);
    }

    // ========= Full analysis tool =========

    @Test
    void solidAnalysisToolRejectsEmptyCode() {
        var tool = new SolidAnalysisTool(null, new com.fasterxml.jackson.databind.ObjectMapper());
        var arg = new com.fasterxml.jackson.databind.ObjectMapper().createObjectNode();
        var result = tool.execute(arg);
        assertTrue(result.has("error"));
    }

    // ========= Helpers =========

    private List<SolidViolation> filterByRule(List<SolidViolation> violations, String rule) {
        return violations.stream().filter(v -> rule.equals(v.rule())).toList();
    }
}
