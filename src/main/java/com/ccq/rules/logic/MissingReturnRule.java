package com.ccq.rules.logic;

import com.ccq.core.Category;
import com.ccq.core.Config;
import com.ccq.core.Defect;
import com.ccq.core.Rule;
import com.ccq.core.RuleIds;
import com.ccq.core.SourceFile;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.stmt.BlockStmt;
import com.github.javaparser.ast.stmt.IfStmt;
import com.github.javaparser.ast.stmt.Statement;

import java.util.List;

public class MissingReturnRule implements Rule {
    @Override
    public String getId() {
        return RuleIds.MISSING_RETURN;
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

        file.getAst().ifPresent(ast -> ast.findAll(MethodDeclaration.class).forEach(method -> {
            if (method.isAbstract() || method.getType().isVoidType()
                    || method.getBody().isEmpty()) {
                return;
            }

            BlockStmt body = method.getBody().get();
            if (!guaranteesReturn(body)) {
                defects.add(defect(file, config, line(method), column(method),
                        "Non-void method may complete without returning a value.",
                        "Ensure every execution path returns a value or throws an exception."));
            }
        }));
    }

    private boolean guaranteesReturn(Statement statement) {
        if (statement.isReturnStmt() || statement.isThrowStmt()) {
            return true;
        }
        if (statement.isIfStmt()) {
            IfStmt ifStmt = statement.asIfStmt();
            if (isConstantTrue(ifStmt.getCondition())) {
                return guaranteesReturn(ifStmt.getThenStmt());
            }
            if (isConstantFalse(ifStmt.getCondition())) {
                return ifStmt.getElseStmt().filter(this::guaranteesReturn).isPresent();
            }
            return ifStmt.getElseStmt()
                    .filter(elseStatement -> guaranteesReturn(ifStmt.getThenStmt())
                            && guaranteesReturn(elseStatement))
                    .isPresent();
        }
        if (statement.isBlockStmt()) {
            for (Statement child : statement.asBlockStmt().getStatements()) {
                if (guaranteesReturn(child)) {
                    return true;
                }
            }
        }
        if (statement.isWhileStmt() && isConstantTrue(statement.asWhileStmt().getCondition())) {
            return guaranteesReturn(statement.asWhileStmt().getBody());
        }
        if (statement.isDoStmt() && isConstantTrue(statement.asDoStmt().getCondition())) {
            return guaranteesReturn(statement.asDoStmt().getBody());
        }
        if (statement.isForStmt()) {
            var forStmt = statement.asForStmt();
            if (forStmt.getCompare().isEmpty()
                    || forStmt.getCompare().filter(this::isConstantTrue).isPresent()) {
                return guaranteesReturn(forStmt.getBody());
            }
        }
        return false;
    }

    private boolean isConstantTrue(Expression expression) {
        return expression.isBooleanLiteralExpr()
                && expression.asBooleanLiteralExpr().getValue();
    }

    private boolean isConstantFalse(Expression expression) {
        return expression.isBooleanLiteralExpr()
                && !expression.asBooleanLiteralExpr().getValue();
    }

    private static int line(Node node) {
        return node.getBegin().map(position -> position.line).orElse(1);
    }

    private static int column(Node node) {
        return node.getBegin().map(position -> position.column).orElse(1);
    }
}
