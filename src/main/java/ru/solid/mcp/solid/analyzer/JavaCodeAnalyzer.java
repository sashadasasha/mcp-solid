package ru.solid.mcp.solid.analyzer;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ParseResult;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.*;
import com.github.javaparser.ast.expr.ConditionalExpr;
import com.github.javaparser.ast.expr.InstanceOfExpr;
import com.github.javaparser.ast.expr.ObjectCreationExpr;
import com.github.javaparser.ast.stmt.*;
import ru.solid.mcp.solid.model.SolidViolation;

import java.util.*;

/**
 * Анализатор Java-кода на соответствие принципам SOLID,
 * основанный на AST (JavaParser).
 * <p>
 * Заменяет предыдущую эвристическую реализацию на базе регулярных выражений.
 */
public class JavaCodeAnalyzer implements CodeAnalyzer {

    // Конкретные классы — кандидаты на нарушение DIP при использовании в полях/конструкторах
    private static final Set<String> CONCRETE_IMPLEMENTATIONS = Set.of(
        "ArrayList", "HashMap", "HashSet", "LinkedList", "TreeMap", "TreeSet",
        "StringBuilder", "StringBuffer",
        "FileWriter", "FileReader", "BufferedReader", "BufferedWriter",
        "FileOutputStream", "FileInputStream",
        "PriorityQueue", "ArrayDeque", "Stack", "Vector"
    );

    // Интерфейсы/абстракции, соответствующие конкретным классам
    private static final Map<String, String> ABSTRACTION_MAP = Map.ofEntries(
        Map.entry("ArrayList", "List"),
        Map.entry("LinkedList", "List"),
        Map.entry("HashMap", "Map"),
        Map.entry("TreeMap", "Map"),
        Map.entry("HashSet", "Set"),
        Map.entry("TreeSet", "Set"),
        Map.entry("StringBuilder", "Appendable"),
        Map.entry("StringBuffer", "Appendable"),
        Map.entry("PriorityQueue", "Queue"),
        Map.entry("ArrayDeque", "Deque"),
        Map.entry("Vector", "List"),
        Map.entry("Stack", "List")
    );

    // Максимально допустимая цикломатическая сложность метода
    private static final int MAX_CYCLOMATIC_COMPLEXITY = 15;

    // Максимально допустимое количество полей класса
    private static final int MAX_FIELDS = 10;

    // Максимально допустимое количество методов в интерфейсе
    private static final int MAX_INTERFACE_METHODS = 7;

    @Override
    public List<SolidViolation> analyze(String sourceCode, String className) {
        Objects.requireNonNull(sourceCode, "sourceCode must not be null");

        var violations = new ArrayList<SolidViolation>();

        JavaParser parser = new JavaParser(new com.github.javaparser.ParserConfiguration()
            .setLanguageLevel(com.github.javaparser.ParserConfiguration.LanguageLevel.JAVA_21));
        ParseResult<CompilationUnit> result = parser.parse(sourceCode);

        if (!result.isSuccessful() || result.getResult().isEmpty()) {
            violations.add(new SolidViolation(
                "PARSE", "MAJOR",
                "Не удалось распарсить Java-код. Проверьте синтаксис.",
                className,
                "Убедитесь, что передан корректный исходный код на Java."
            ));
            return violations;
        }

        CompilationUnit cu = result.getResult().get();

        violations.addAll(checkSingleResponsibility(cu, className));
        violations.addAll(checkOpenClosed(cu, className));
        violations.addAll(checkLiskovSubstitution(cu, className));
        violations.addAll(checkInterfaceSegregation(cu, className));
        violations.addAll(checkDependencyInversion(cu, className));

        return violations;
    }

    // ========= SRP =========

    private List<SolidViolation> checkSingleResponsibility(CompilationUnit cu, String className) {
        var violations = new ArrayList<SolidViolation>();

        for (var typeDecl : cu.findAll(ClassOrInterfaceDeclaration.class)) {
            if (typeDecl.isAnnotationDeclaration() || typeDecl.isInterface()) continue;
            String resolvedName = resolveName(typeDecl, className);

            // Считаем количество полей
            long fieldCount = typeDecl.getFields().stream()
                .flatMap(f -> f.getVariables().stream())
                .count();

            if (fieldCount > MAX_FIELDS) {
                violations.add(new SolidViolation(
                    "SRP", "MAJOR",
                    "Класс содержит " + fieldCount + " полей (максимум: " + MAX_FIELDS + "). " +
                        "Большое количество полей может указывать на несколько ответственностей.",
                    resolvedName,
                    "Разделите класс на несколько, сгруппировав связанные поля и методы."
                ));
            }

            // Анализируем каждый метод на цикломатическую сложность
            for (var method : typeDecl.getMethods()) {
                int complexity = computeCyclomaticComplexity(method);

                if (complexity > MAX_CYCLOMATIC_COMPLEXITY) {
                    violations.add(new SolidViolation(
                        "SRP", "MINOR",
                        "Метод '" + method.getNameAsString() + "' имеет цикломатическую сложность " + complexity +
                            " (максимум: " + MAX_CYCLOMATIC_COMPLEXITY + "). Высокая сложность усложняет поддержку.",
                        resolvedName + "." + method.getNameAsString() + "()",
                        "Разделите метод на несколько меньших методов с единой ответственностью."
                    ));
                }

                // Проверяем длину метода в строках кода
                var begin = method.getBegin();
                var end = method.getEnd();
                if (begin.isPresent() && end.isPresent()) {
                    int lineCount = end.get().line - begin.get().line;
                    if (lineCount > 80) {
                        violations.add(new SolidViolation(
                            "SRP", "INFO",
                            "Метод '" + method.getNameAsString() + "' содержит " + lineCount + " строк. " +
                                "Рассмотрите возможность декомпозиции.",
                            resolvedName + "." + method.getNameAsString() + "()",
                            "Выделите подметоды или отдельные классы для каждой операции."
                        ));
                    }
                }
            }
        }

        return violations;
    }

    /**
     * Вычисляет цикломатическую сложность метода по МакКейбу.
     */
    private int computeCyclomaticComplexity(MethodDeclaration method) {
        var body = method.getBody();
        if (body.isEmpty()) return 1;

        int complexity = 1; // базовый путь

        var stmts = body.get().findAll(Statement.class);
        for (var stmt : stmts) {
            if (stmt instanceof IfStmt) {
                complexity++;
            } else if (stmt instanceof WhileStmt || stmt instanceof DoStmt) {
                complexity++;
            } else if (stmt instanceof ForStmt || stmt instanceof ForEachStmt) {
                complexity++;
            } else if (stmt instanceof SwitchStmt) {
                // Каждый case увеличивает сложность
                complexity += stmt.findAll(SwitchEntry.class).size();
            } else if (stmt instanceof TryStmt tryStmt) {
                complexity += tryStmt.getCatchClauses().size();
            }
        }

        // Учитываем логические операторы в условиях
        var conditions = body.get().findAll(ConditionalExpr.class);
        for (var cond : conditions) {
            complexity++;
        }

        return complexity;
    }

    // ========= OCP =========

    private List<SolidViolation> checkOpenClosed(CompilationUnit cu, String className) {
        var violations = new ArrayList<SolidViolation>();

        // Поиск instanceof с приведением типа внутри if
        var instanceOfExprs = cu.findAll(InstanceOfExpr.class);
        for (var expr : instanceOfExprs) {
            if (isInsideIfCondition(expr)) {
                violations.add(new SolidViolation(
                    "OCP", "MAJOR",
                    "Использование instanceof с проверкой типа в условии. " +
                        "При добавлении новых типов придётся менять этот код.",
                    className,
                    "Замените instanceof на полиморфный вызов через интерфейс (паттерн Visitor или Strategy)."
                ));
            }
        }

        return violations;
    }

    // ========= LSP =========

    private List<SolidViolation> checkLiskovSubstitution(CompilationUnit cu, String className) {
        var violations = new ArrayList<SolidViolation>();

        for (var typeDecl : cu.findAll(ClassOrInterfaceDeclaration.class)) {
            if (typeDecl.isAnnotationDeclaration()) continue;
            String resolvedName = resolveName(typeDecl, className);

            for (var method : typeDecl.getMethods()) {
                // 1. Метод кидает UnsupportedOperationException
                var throwStmts = method.findAll(ThrowStmt.class);
                for (var throwStmt : throwStmts) {
                    var expr = throwStmt.getExpression();
                    if (expr.toString().contains("UnsupportedOperationException")) {
                        violations.add(new SolidViolation(
                            "LSP", "CRITICAL",
                            "Метод '" + method.getNameAsString() + "' кидает UnsupportedOperationException. " +
                                "Подтип не полностью взаимозаменяем с базовым типом.",
                            resolvedName + "." + method.getNameAsString() + "()",
                            "Пересмотрите иерархию: возможно, операция не является общей для всех подтипов."
                        ));
                    }
                }

                // 2. Метод возвращает null там, где ожидается non-null
                if (!method.getType().isPrimitiveType() && !method.getType().isVoidType()) {
                    var returnStmts = method.findAll(ReturnStmt.class);
                    for (var returnStmt : returnStmts) {
                        var retExpr = returnStmt.getExpression();
                        if (retExpr.isPresent() && retExpr.get().isNullLiteralExpr()) {
                            violations.add(new SolidViolation(
                                "LSP", "MAJOR",
                                "Метод '" + method.getNameAsString() + "' возвращает null вместо объекта. " +
                                    "Клиенты базового типа могут не ожидать null.",
                                resolvedName + "." + method.getNameAsString() + "()",
                                "Рассмотрите использование Optional или паттерна Null Object."
                            ));
                        }
                    }
                }

                // 3. Метод — пустая заглушка
                if (method.getBody().isPresent()) {
                    var bodyStmts = method.getBody().get().getStatements();
                    if (bodyStmts.isEmpty() && !method.isAbstract()) {
                        violations.add(new SolidViolation(
                            "LSP", "MINOR",
                            "Метод '" + method.getNameAsString() + "' — пустая заглушка. " +
                                "Подтип не предоставляет реализации, что может нарушать LSP.",
                            resolvedName + "." + method.getNameAsString() + "()",
                            "Реализуйте метод или сделайте класс абстрактным."
                        ));
                    }
                }
            }
        }

        return violations;
    }

    // ========= ISP =========

    private List<SolidViolation> checkInterfaceSegregation(CompilationUnit cu, String className) {
        var violations = new ArrayList<SolidViolation>();

        for (var typeDecl : cu.findAll(ClassOrInterfaceDeclaration.class)) {
            if (!typeDecl.isInterface()) continue;

            String resolvedName = resolveName(typeDecl, className);

            // Считаем количество объявленных методов
            long declaredMethodCount = typeDecl.getMethods().size();

            if (declaredMethodCount > MAX_INTERFACE_METHODS) {
                violations.add(new SolidViolation(
                    "ISP", "CRITICAL",
                    "Интерфейс '" + resolvedName + "' содержит " + declaredMethodCount +
                        " методов (максимум: " + MAX_INTERFACE_METHODS + "). " +
                        "Клиенты могут зависеть от методов, которые не используют.",
                    resolvedName,
                    "Разделите интерфейс на несколько специализированных (например, по функциональным группам)."
                ));
            } else if (declaredMethodCount > 4) {
                violations.add(new SolidViolation(
                    "ISP", "INFO",
                    "Интерфейс '" + resolvedName + "' содержит " + declaredMethodCount + " методов. " +
                        "Проверьте, все ли они необходимы каждому клиенту.",
                    resolvedName,
                    "Рассмотрите возможность разделения интерфейса."
                ));
            }
        }

        return violations;
    }

    // ========= DIP =========

    private List<SolidViolation> checkDependencyInversion(CompilationUnit cu, String className) {
        var violations = new ArrayList<SolidViolation>();

        // DIP проверяется на уровне полей класса и параметров конструктора,
        // но НЕ на уровне локальных переменных в методах.
        for (var typeDecl : cu.findAll(ClassOrInterfaceDeclaration.class)) {
            if (typeDecl.isInterface() || typeDecl.isAnnotationDeclaration()) continue;
            String resolvedName = resolveName(typeDecl, className);

            // 1. Поля класса с конкретными реализациями
            for (var field : typeDecl.getFields()) {
                for (var variable : field.getVariables()) {
                    var type = variable.getType();
                    String typeName = type.getElementType().asString();
                    String baseType = typeName.replaceAll("<.*>", "").trim();

                    if (CONCRETE_IMPLEMENTATIONS.contains(baseType)) {
                        String abstraction = ABSTRACTION_MAP.getOrDefault(baseType, "интерфейс/абстракцию");
                        violations.add(new SolidViolation(
                            "DIP", "MAJOR",
                            "Поле '" + variable.getNameAsString() + "' имеет конкретный тип " + baseType + ". " +
                                "Модули верхнего уровня не должны зависеть от конкретных реализаций.",
                            resolvedName + "." + variable.getNameAsString(),
                            "Замените тип с " + baseType + " на " + abstraction + "."
                        ));
                    }
                }
            }

            // 2. Параметры конструктора с конкретными реализациями
            for (var constructor : typeDecl.getConstructors()) {
                for (var param : constructor.getParameters()) {
                    String typeName = param.getType().getElementType().asString();
                    String baseType = typeName.replaceAll("<.*>", "").trim();

                    if (CONCRETE_IMPLEMENTATIONS.contains(baseType)) {
                        String abstraction = ABSTRACTION_MAP.getOrDefault(baseType, "интерфейс/абстракцию");
                        violations.add(new SolidViolation(
                            "DIP", "MAJOR",
                            "Параметр конструктора '" + param.getNameAsString() + "' имеет конкретный тип " + baseType + ". " +
                                "Зависимости должны быть абстракциями.",
                            resolvedName + "(" + param.getNameAsString() + ")",
                            "Замените тип параметра с " + baseType + " на " + abstraction + "."
                        ));
                    }
                }
            }

            // 3. Методы, создающие конкретные реализации через new (в теле метода)
            for (var method : typeDecl.getMethods()) {
                if (method.getBody().isEmpty()) continue;

                var creations = method.getBody().get().findAll(ObjectCreationExpr.class);
                for (var creation : creations) {
                    String createdType = creation.getTypeAsString();
                    for (var entry : CONCRETE_IMPLEMENTATIONS) {
                        if (createdType.contains(entry)) {
                            violations.add(new SolidViolation(
                                "DIP", "MINOR",
                                "Метод '" + method.getNameAsString() + "' создаёт экземпляр " + entry + " через new. " +
                                    "Предпочитайте внедрение зависимостей.",
                                resolvedName + "." + method.getNameAsString() + "()",
                                "Вынесите создание " + entry + " за пределы метода (через параметр или DI)."
                            ));
                            break;
                        }
                    }
                }
            }
        }

        return violations;
    }

    // ========= Утилиты =========

    private String resolveName(ClassOrInterfaceDeclaration typeDecl, String providedName) {
        String name = typeDecl.getNameAsString();
        if (name != null && !name.isEmpty()) {
            return typeDecl.getFullyQualifiedName().orElse(name);
        }
        return providedName != null ? providedName : "Unknown";
    }

    private boolean isInsideIfCondition(InstanceOfExpr expr) {
        var parentNode = expr.getParentNode();
        while (parentNode.isPresent()) {
            var node = parentNode.get();
            if (node instanceof IfStmt) {
                return true;
            }
            // Если мы в блоке или выражении — поднимаемся выше
            parentNode = node.getParentNode();
        }
        return false;
    }
}
