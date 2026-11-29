package com.ccq.rules.logic;

import com.ccq.core.Category;
import com.ccq.core.Config;
import com.ccq.core.Defect;
import com.ccq.core.Rule;
import com.ccq.core.RuleIds;
import com.ccq.core.SourceFile;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.stmt.IfStmt;
import com.github.javaparser.ast.stmt.Statement;

import java.util.List;

public class EmptyBranchRule implements Rule {
    @Override
    public String getId() {
        return RuleIds.EMPTY_BRANCH;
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

        file.getAst().ifPresent(ast -> ast.findAll(IfStmt.class).forEach(ifStmt -> {
            if (isEmpty(ifStmt.getThenStmt())) {
                defects.add(defect(file, config, line(ifStmt), column(ifStmt),
                        "The if branch is empty.",
                        "Add the intended behavior or remove the empty branch."));
            }
            if (ifStmt.getElseStmt().isPresent() && isEmpty(ifStmt.getElseStmt().get())) {
                defects.add(defect(file, config, line(ifStmt.getElseStmt().get()),
                        column(ifStmt.getElseStmt().get()),
                        "The else branch is empty.",
                        "Add the intended behavior or remove the empty branch."));
            }
        }));
    }

    private boolean isEmpty(Statement statement) {
        if (statement.isEmptyStmt()) {
            return true;
        }
        return statement.isBlockStmt() && statement.asBlockStmt().getStatements().isEmpty();
    }

    private static int line(Node node) {
        return node.getBegin().map(position -> position.line).orElse(1);
    }

    private static int column(Node node) {
        return node.getBegin().map(position -> position.column).orElse(1);
    }
}
