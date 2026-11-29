package com.ccq.rules.logic;

import com.ccq.core.Category;
import com.ccq.core.Config;
import com.ccq.core.Defect;
import com.ccq.core.Rule;
import com.ccq.core.RuleIds;
import com.ccq.core.SourceFile;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.expr.AssignExpr;
import com.github.javaparser.ast.expr.BinaryExpr;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.UnaryExpr;
import com.github.javaparser.ast.stmt.ForStmt;
import com.github.javaparser.ast.stmt.WhileStmt;

import java.util.List;

public class IncorrectLoopRule implements Rule {
    @Override
    public String getId() {
        return RuleIds.INCORRECT_LOOP;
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

        file.getAst().ifPresent(ast -> {
            ast.findAll(ForStmt.class).forEach(loop -> {
                if (loop.getCompare().isEmpty()) {
                    return;
                }
                String condition = loop.getCompare().get().toString();
                Integer requiredDirection = directionFromCondition(condition);
                if (requiredDirection == null) return;
                for (Expression update : loop.getUpdate()) {
                    Integer updateDirection = directionFromUpdate(update);
                    if (updateDirection != null && updateDirection != requiredDirection) {
                        defects.add(defect(file, config, line(loop), column(loop),
                                "The loop counter moves in the wrong direction for its condition.",
                                "Make the loop update move toward the terminating condition."));
                        break;
                    }
                }
            });

            ast.findAll(WhileStmt.class).forEach(loop -> {
                Integer requiredDirection = requiredDirection(loop.getCondition());
                if (requiredDirection == null) {
                    return;
                }
                String variable = variableName(loop.getCondition());
                if (variable == null) {
                    return;
                }

                loop.getBody().findAll(UnaryExpr.class).forEach(update -> {
                    Integer updateDirection = unaryDirection(update);
                    if (updateDirection != null && updateDirection != requiredDirection
                            && update.getExpression().isNameExpr()
                            && update.getExpression().asNameExpr().getNameAsString().equals(variable)) {
                        defects.add(defect(file, config, line(loop), column(loop),
                                "The loop counter moves in the wrong direction for its condition.",
                                "Make the loop update move toward the terminating condition."));
                    }
                });
            });
        });
    }

    private Integer requiredDirection(Expression condition) {
        if (!condition.isBinaryExpr()) {
            return null;
        }
        BinaryExpr binary = condition.asBinaryExpr();
        return switch (binary.getOperator()) {
            case LESS, LESS_EQUALS -> 1;
            case GREATER, GREATER_EQUALS -> -1;
            default -> null;
        };
    }

    private Integer directionFromCondition(String condition) {
        if (condition.contains("<")) {
            return 1;
        }
        if (condition.contains(">")) {
            return -1;
        }
        return null;
    }

    private Integer directionFromUpdate(Expression update) {
        String text = update.toString();
        if (text.contains("++")) {
            return 1;
        }
        if (text.contains("--")) {
            return -1;
        }
        return null;
    }

    private Integer updateDirection(Expression update, String variable) {
        if (update.isUnaryExpr()) {
            UnaryExpr unary = update.asUnaryExpr();
            if (!unary.getExpression().isNameExpr()
                    || !unary.getExpression().asNameExpr().getNameAsString().equals(variable)) {
                return null;
            }
            String text = unary.toString();
            if (text.contains("++")) {
                return 1;
            }
            if (text.contains("--")) {
                return -1;
            }
            return unaryDirection(unary);
        }
        if (update.isAssignExpr()) {
            AssignExpr assign = update.asAssignExpr();
            if (!assign.getTarget().isNameExpr()
                    || !assign.getTarget().asNameExpr().getNameAsString().equals(variable)) {
                return null;
            }
            if (assign.getOperator() == AssignExpr.Operator.PLUS
                    || assign.getOperator() == AssignExpr.Operator.ASSIGN) {
                String value = assign.getValue().toString();
                if (value.matches(variable + "\\s*\\+\\s*1") || assign.getValue().isIntegerLiteralExpr()
                        && assign.getOperator() == AssignExpr.Operator.PLUS) {
                    return 1;
                }
            }
            if (assign.getOperator() == AssignExpr.Operator.MINUS
                    || assign.getOperator() == AssignExpr.Operator.ASSIGN) {
                String value = assign.getValue().toString();
                if (value.matches(variable + "\\s*-\\s*1")) {
                    return -1;
                }
            }
        }
        return null;
    }

    private Integer unaryDirection(UnaryExpr unary) {
        return switch (unary.getOperator()) {
            case PREFIX_INCREMENT, POSTFIX_INCREMENT -> 1;
            case PREFIX_DECREMENT, POSTFIX_DECREMENT -> -1;
            default -> null;
        };
    }

    private String variableName(Expression condition) {
        if (!condition.isBinaryExpr()) {
            return null;
        }
        Expression left = condition.asBinaryExpr().getLeft();
        if (left.isNameExpr()) {
            return left.asNameExpr().getNameAsString();
        }
        return null;
    }

    private static int line(Node node) {
        return node.getBegin().map(position -> position.line).orElse(1);
    }

    private static int column(Node node) {
        return node.getBegin().map(position -> position.column).orElse(1);
    }
}
