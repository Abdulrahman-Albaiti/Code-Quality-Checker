package com.ccq.rules.logic;

import com.ccq.core.Category;
import com.ccq.core.Config;
import com.ccq.core.Defect;
import com.ccq.core.Rule;
import com.ccq.core.RuleIds;
import com.ccq.core.SourceFile;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.stmt.DoStmt;
import com.github.javaparser.ast.stmt.ForStmt;
import com.github.javaparser.ast.stmt.WhileStmt;

import java.util.List;

public class InfiniteLoopRule implements Rule {
    @Override
    public String getId() {
        return RuleIds.INFINITE_LOOP;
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
            ast.findAll(WhileStmt.class).forEach(loop -> {
                if (isConstantTrue(loop.getCondition())) {
                    addDefect(file, config, defects, loop);
                }
            });
            ast.findAll(DoStmt.class).forEach(loop -> {
                if (isConstantTrue(loop.getCondition())) {
                    addDefect(file, config, defects, loop);
                }
            });
            ast.findAll(ForStmt.class).forEach(loop -> {
                if (loop.getCompare().isEmpty() || loop.getCompare().filter(InfiniteLoopRule::isConstantTrue).isPresent()) {
                    addDefect(file, config, defects, loop);
                }
            });
        });
    }

    private void addDefect(SourceFile file, Config config, List<Defect> defects, Node loop) {
        defects.add(defect(file, config, line(loop), column(loop),
                "Loop condition is always true or has no terminating condition.",
                "Add a reachable termination condition or break when the loop is complete."));
    }

    private static boolean isConstantTrue(Expression expression) {
        return expression.isBooleanLiteralExpr()
                && expression.asBooleanLiteralExpr().getValue();
    }

    private static int line(Node node) {
        return node.getBegin().map(position -> position.line).orElse(1);
    }

    private static int column(Node node) {
        return node.getBegin().map(position -> position.column).orElse(1);
    }
}
