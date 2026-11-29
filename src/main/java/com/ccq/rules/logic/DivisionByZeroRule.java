package com.ccq.rules.logic;

import com.ccq.core.Category;
import com.ccq.core.Config;
import com.ccq.core.Defect;
import com.ccq.core.Rule;
import com.ccq.core.RuleIds;
import com.ccq.core.SourceFile;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.expr.BinaryExpr;
import com.github.javaparser.ast.expr.Expression;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.List;

public class DivisionByZeroRule implements Rule {
    @Override
    public String getId() {
        return RuleIds.DIVISION_BY_ZERO;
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
            if (expression.getOperator() != BinaryExpr.Operator.DIVIDE
                    && expression.getOperator() != BinaryExpr.Operator.REMAINDER) {
                return;
            }
            if (evaluatesToZero(expression.getRight())) {
                defects.add(defect(file, config, line(expression), column(expression),
                        "The divisor is zero, which will cause an arithmetic exception.",
                        "Check for zero before dividing or use a safe fallback."));
            }
        }));
    }

    private boolean evaluatesToZero(Expression expression) {
        if (isNumericLiteral(expression)) {
            return parseNumericZero(expression.toString());
        }
        if (expression.isUnaryExpr()) {
            var unary = expression.asUnaryExpr();
            if (unary.getOperator() == com.github.javaparser.ast.expr.UnaryExpr.Operator.MINUS
                    || unary.getOperator() == com.github.javaparser.ast.expr.UnaryExpr.Operator.PLUS) {
                return evaluatesToZero(unary.getExpression());
            }
        }
        if (expression.isBinaryExpr()) {
            BigDecimal left = evaluateNumber(expression.asBinaryExpr().getLeft());
            BigDecimal right = evaluateNumber(expression.asBinaryExpr().getRight());
            if (left == null || right == null) {
                return false;
            }
            try {
                BigDecimal result = switch (expression.asBinaryExpr().getOperator()) {
                    case PLUS -> left.add(right);
                    case MINUS -> left.subtract(right);
                    case MULTIPLY -> left.multiply(right);
                    case DIVIDE -> left.divide(right);
                    case REMAINDER -> left.remainder(right);
                    default -> null;
                };
                return result != null && result.compareTo(BigDecimal.ZERO) == 0;
            } catch (ArithmeticException ignored) {
                return false;
            }
        }
        return false;
    }

    private boolean parseNumericZero(String text) {
        String normalized = text.replace("_", "").trim();
        normalized = normalized.replaceAll("(?i)[lfd]$", "");
        if (normalized.isEmpty()) {
            return false;
        }
        try {
            if (normalized.toLowerCase().startsWith("0x")) {
                return new BigInteger(normalized.substring(2), 16).signum() == 0;
            }
            if (normalized.toLowerCase().startsWith("0b")) {
                return new BigInteger(normalized.substring(2), 2).signum() == 0;
            }
            return new BigDecimal(normalized).compareTo(BigDecimal.ZERO) == 0;
        } catch (NumberFormatException ignored) {
            return false;
        }
    }

    private BigDecimal evaluateNumber(Expression expression) {
        if (isNumericLiteral(expression)) {
            String text = expression.toString().replace("_", "").trim()
                    .replaceAll("(?i)[lfd]$", "");
            try {
                if (text.toLowerCase().startsWith("0x")) {
                    return new BigDecimal(new BigInteger(text.substring(2), 16));
                }
                if (text.toLowerCase().startsWith("0b")) {
                    return new BigDecimal(new BigInteger(text.substring(2), 2));
                }
                return new BigDecimal(text);
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        if (expression.isUnaryExpr()) {
            BigDecimal value = evaluateNumber(expression.asUnaryExpr().getExpression());
            if (value == null) {
                return null;
            }
            return expression.asUnaryExpr().getOperator()
                    == com.github.javaparser.ast.expr.UnaryExpr.Operator.MINUS
                    ? value.negate() : value;
        }
        if (expression.isBinaryExpr()) {
            var binary = expression.asBinaryExpr();
            BigDecimal left = evaluateNumber(binary.getLeft());
            BigDecimal right = evaluateNumber(binary.getRight());
            if (left == null || right == null) {
                return null;
            }
            try {
                return switch (binary.getOperator()) {
                    case PLUS -> left.add(right);
                    case MINUS -> left.subtract(right);
                    case MULTIPLY -> left.multiply(right);
                    case DIVIDE -> left.divide(right);
                    case REMAINDER -> left.remainder(right);
                    default -> null;
                };
            } catch (ArithmeticException ignored) {
                return null;
            }
        }
        return null;
    }

    private boolean isNumericLiteral(Expression expression) {
        return expression.isIntegerLiteralExpr()
                || expression.isLongLiteralExpr()
                || expression.isDoubleLiteralExpr();
    }

    private static int line(Node node) {
        return node.getBegin().map(position -> position.line).orElse(1);
    }

    private static int column(Node node) {
        return node.getBegin().map(position -> position.column).orElse(1);
    }
}
