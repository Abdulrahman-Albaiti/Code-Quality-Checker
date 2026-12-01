package com.ccq.rules.quality;

import com.ccq.core.*;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.BodyDeclaration;
import com.github.javaparser.ast.stmt.*;

import java.util.List;

public class DeepNestingRule implements Rule {

    @Override
    public String getId() {
        return RuleIds.DEEP_NESTING;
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
        int maxDepth = config.getInt("quality.maxNestingDepth", 3);

        file.getAst().ifPresent(ast -> ast.walk(node -> {
            if (isNesting(node)) {
                int depth = getDepth(node);
                if (depth > maxDepth) {
                    int line = node.getBegin().map(p -> p.line).orElse(1);
                    int col = node.getBegin().map(p -> p.column).orElse(1);
                    defects.add(defect(file, config, line, col,
                            "Code nesting depth is " + depth + " (limit: " + maxDepth + ").",
                            "Extract inner logic into a separate method."));
                }
            }
        }));
    }


    private boolean isNesting(Node node) {
        return node instanceof IfStmt || node instanceof ForStmt
                || node instanceof ForEachStmt || node instanceof WhileStmt
                || node instanceof DoStmt;
    }
    //how many sentences
    private int getDepth(Node node) {
        int depth = 0;
        Node current = node;
        while (current != null && !(current instanceof BodyDeclaration)) {
            if (isNesting(current)) {
                depth++;
            }
            current = current.getParentNode().orElse(null);
        }
        return depth;
    }
}