package com.ccq.rules.quality;

import com.ccq.core.*;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.*;

import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

public class PoorNamingRule implements Rule {

    private static final Pattern PASCAL_CASE = Pattern.compile("[A-Z][A-Za-z0-9]*");
    private static final Pattern CAMEL_CASE = Pattern.compile("[a-z][A-Za-z0-9]*");
    private static final Pattern UPPER_SNAKE = Pattern.compile("[A-Z][A-Z0-9_]*");

    @Override
    public String getId() {
        return RuleIds.POOR_NAMING;
    }

    @Override
    public Category getCategory() {
        return Category.QUALITY;
    }

    @Override
    public void check(SourceFile file, Config config, List<Defect> defects) {
        if (file == null || !file.isParsed()) {
            return;
        }
        Set<String> allowedShort = config.getSet("quality.allowedShortNames");

        file.getAst().ifPresent(ast -> {
            //name of classes
            for (ClassOrInterfaceDeclaration cls : ast.findAll(ClassOrInterfaceDeclaration.class)) {
                String name = cls.getNameAsString();
                if (!PASCAL_CASE.matcher(name).matches()) {
                    addDefect(file, config, defects, cls.getName(),
                            "Class name '" + name + "' must follow PascalCase.",
                            "Start with an uppercase letter and avoid underscores.");
                }
            }

            //name of methods
            for (MethodDeclaration method : ast.findAll(MethodDeclaration.class)) {
                if (method.isAnnotationPresent("Override")) continue;
                String name = method.getNameAsString();
                if (!CAMEL_CASE.matcher(name).matches()) {
                    addDefect(file, config, defects, method.getName(),
                            "Method name '" + name + "' must follow camelCase.",
                            "Start with a lowercase letter and avoid underscores.");
                }
            }

            // name of fields
            for (VariableDeclarator var : ast.findAll(VariableDeclarator.class)) {
                boolean isConstant = var.getParentNode()
                        .filter(p -> p instanceof FieldDeclaration f && f.isStatic() && f.isFinal())
                        .isPresent();
                checkVarName(file, config, defects, allowedShort, var.getName(), isConstant);
            }

            // name of parameters
            for (Parameter param : ast.findAll(Parameter.class)) {
                checkVarName(file, config, defects, allowedShort, param.getName(), false);
            }
        });
    }

    private void checkVarName(SourceFile file, Config config, List<Defect> defects,
                              Set<String> allowedShort, Node nameNode, boolean isConstant) {
        String name = nameNode.toString();

        if (name.length() == 1) {
            if (!allowedShort.contains(name)) {
                addDefect(file, config, defects, nameNode,
                        "Variable name '" + name + "' is too short.",
                        "Use a descriptive name instead of a single character.");
            }
            return;
        }

        //name of constants
        boolean valid = isConstant
                ? UPPER_SNAKE.matcher(name).matches() || CAMEL_CASE.matcher(name).matches()
                : CAMEL_CASE.matcher(name).matches();

        if (!valid) {
            addDefect(file, config, defects, nameNode,
                    "Identifier '" + name + "' does not follow naming conventions.",
                    "Use camelCase for variables or UPPER_SNAKE_CASE for constants.");
        }
    }

    private void addDefect(SourceFile file, Config config, List<Defect> defects,
                           Node node, String message, String suggestion) {
        int line = node.getBegin().map(p -> p.line).orElse(1);
        int col = node.getBegin().map(p -> p.column).orElse(1);
        defects.add(defect(file, config, line, col, message, suggestion));
    }
}