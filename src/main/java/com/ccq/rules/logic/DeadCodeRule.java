package com.ccq.rules.logic;

import com.ccq.core.Category;
import com.ccq.core.Config;
import com.ccq.core.Defect;
import com.ccq.core.Rule;
import com.ccq.core.RuleIds;
import com.ccq.core.SourceFile;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.NodeList;
import com.github.javaparser.ast.stmt.BlockStmt;
import com.github.javaparser.ast.stmt.BreakStmt;
import com.github.javaparser.ast.stmt.ContinueStmt;
import com.github.javaparser.ast.stmt.IfStmt;
import com.github.javaparser.ast.stmt.Statement;
import com.github.javaparser.ast.stmt.SwitchEntry;
import com.github.javaparser.ast.stmt.ReturnStmt;
import com.github.javaparser.ast.stmt.ThrowStmt;

import java.util.List;

public class DeadCodeRule implements Rule {
    @Override
    public String getId() {
        return RuleIds.DEAD_CODE;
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
            ast.findAll(BlockStmt.class).forEach(block ->
                    reportAfterTerminator(file, config, defects, block.getStatements()));

            ast.findAll(SwitchEntry.class).forEach(entry ->
                    reportAfterTerminator(file, config, defects, entry.getStatements()));
        });
    }

    private void reportAfterTerminator(SourceFile file, Config config, List<Defect> defects,
                                       NodeList<Statement> statements) {
        boolean unreachable = false;
        for (Statement statement : statements) {
            if (unreachable) {
                defects.add(defect(file, config, line(statement), column(statement),
                        "Unreachable code appears after a terminating statement.",
                        "Remove the unreachable statement or change the control flow."));
                continue;
            }
            if (isTerminator(statement)) {
                unreachable = true;
            }
        }
    }

    private boolean isTerminator(Statement statement) {
        if (statement.isReturnStmt() || statement.isThrowStmt()
                || statement.isBreakStmt() || statement.isContinueStmt()) {
            return true;
        }
        if (statement.isIfStmt()) {
            IfStmt ifStmt = statement.asIfStmt();
            return ifStmt.getElseStmt().isPresent()
                    && guaranteesTermination(ifStmt.getThenStmt())
                    && guaranteesTermination(ifStmt.getElseStmt().get());
        }
        return false;
    }

    private boolean guaranteesTermination(Statement statement) {
        if (statement.isReturnStmt() || statement.isThrowStmt()
                || statement.isBreakStmt() || statement.isContinueStmt()) {
            return true;
        }
        if (statement.isBlockStmt()) {
            for (Statement child : statement.asBlockStmt().getStatements()) {
                if (isTerminator(child)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static int line(Node node) {
        return node.getBegin().map(position -> position.line).orElse(1);
    }

    private static int column(Node node) {
        return node.getBegin().map(position -> position.column).orElse(1);
    }
}
