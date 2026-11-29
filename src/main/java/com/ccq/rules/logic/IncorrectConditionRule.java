package com.ccq.rules.logic;

import com.ccq.core.Category;
import com.ccq.core.Config;
import com.ccq.core.Defect;
import com.ccq.core.Rule;
import com.ccq.core.RuleIds;
import com.ccq.core.SourceFile;
import com.github.javaparser.ast.expr.BinaryExpr;
import com.github.javaparser.ast.expr.Expression;

import java.util.List;

public class IncorrectConditionRule implements Rule {
    @Override
    public String getId() {
        return RuleIds.INCORRECT_CONDITION;
    }

    @Override
    public Category getCategory() {
        return Category.LOGIC;
    }

    @Override
    public void check(SourceFile file, Config config, List<Defect> defects) {
        if (file == null || defects == null || !file.isParsed()) {
            return;
        }

        file.getAst().ifPresent(ast -> ast.findAll(BinaryExpr.class).forEach(expression -> {
            if (expression.getOperator() != BinaryExpr.Operator.EQUALS
                    && expression.getOperator() != BinaryExpr.Operator.NOT_EQUALS) {
                return;
            }

            if (isStringExpression(expression.getLeft()) || isStringExpression(expression.getRight())) {
                defects.add(defect(file, config, line(expression), column(expression),
                        "Object or String values may be compared by reference instead of content.",
                        "Use equals() or Objects.equals() for reference-type comparisons."));
            }
        }));
    }

    private static boolean isStringExpression(Expression expression) {
        if (expression.isStringLiteralExpr() || expression.isCharLiteralExpr()) {
            return true;
        }

        try {
            return expression.calculateResolvedType().isReferenceType();
        } catch (RuntimeException ignored) {
            String text = expression.toString();
            return text.startsWith("\"") || text.contains(".toString()");
        }
    }

    private static int line(com.github.javaparser.ast.Node node) {
        return node.getBegin().map(position -> position.line).orElse(1);
    }

    private static int column(com.github.javaparser.ast.Node node) {
        return node.getBegin().map(position -> position.column).orElse(1);
    }
}
