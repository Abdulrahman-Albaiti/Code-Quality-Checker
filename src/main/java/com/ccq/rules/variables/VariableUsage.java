package com.ccq.rules.variables;

import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.VariableDeclarator;
import com.github.javaparser.ast.expr.AssignExpr;
import com.github.javaparser.ast.expr.NameExpr;
import com.github.javaparser.ast.expr.UnaryExpr;
import com.github.javaparser.ast.expr.VariableDeclarationExpr;
import com.github.javaparser.ast.stmt.ExpressionStmt;
import com.github.javaparser.ast.stmt.ForEachStmt;
import com.github.javaparser.ast.stmt.ForStmt;
import com.github.javaparser.ast.stmt.TryStmt;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Counts how many times every local variable is read and written.
 * Used by {@link UnusedVariableRule} and {@link NeverUsedVariableRule}.
 */
final class VariableUsage {

    /** One local variable with its usage counts. */
    record Info(VariableDeclarator declarator, int reads, int writes) {
    }

    private VariableUsage() {
    }

    static List<Info> scan(CompilationUnit cu) {
        List<Info> result = new ArrayList<>();
        for (VariableDeclarator decl : cu.findAll(VariableDeclarator.class)) {
            if (!(decl.getParentNode().orElse(null) instanceof VariableDeclarationExpr vde)) {
                continue; // field, not a local variable
            }
            Optional<Node> scopeRoot = scopeRootOf(vde);
            if (scopeRoot.isEmpty() || decl.getNameAsString().equals("_")) {
                continue;
            }
            boolean isForEach = vde.getParentNode().orElse(null) instanceof ForEachStmt;
            int writes = (decl.getInitializer().isPresent() || isForEach) ? 1 : 0;
            int reads = 0;

            String name = decl.getNameAsString();
            var declEnd = decl.getEnd();
            for (NameExpr use : scopeRoot.get().findAll(NameExpr.class)) {
                if (!use.getNameAsString().equals(name)) continue;
                // A use before the declaration refers to something else (e.g. a field).
                if (declEnd.isPresent() && use.getBegin().isPresent()
                        && !use.getBegin().get().isAfter(declEnd.get())) {
                    continue;
                }
                switch (classify(use)) {
                    case WRITE -> writes++;
                    case READ -> reads++;
                }
            }
            result.add(new Info(decl, reads, writes));
        }
        return result;
    }

    /** The node inside which this variable is visible, or empty if we should ignore it. */
    private static Optional<Node> scopeRootOf(VariableDeclarationExpr vde) {
        Node parent = vde.getParentNode().orElse(null);
        if (parent == null) return Optional.empty();
        if (parent instanceof TryStmt) return Optional.empty();      // try-with-resources
        if (parent instanceof ExpressionStmt) return parent.getParentNode();
        if (parent instanceof ForStmt || parent instanceof ForEachStmt) return Optional.of(parent);
        return Optional.empty();
    }

    private enum Use { READ, WRITE }

    private static Use classify(NameExpr use) {
        Node parent = use.getParentNode().orElse(null);
        if (parent instanceof AssignExpr assign && assign.getTarget() == use) {
            if (assign.getOperator() == AssignExpr.Operator.ASSIGN) return Use.WRITE;
            return valueIsDiscarded(assign) ? Use.WRITE : Use.READ;   // x += 1;
        }
        if (parent instanceof UnaryExpr unary && isIncDec(unary)) {
            return valueIsDiscarded(unary) ? Use.WRITE : Use.READ;     // x++;
        }
        return Use.READ;
    }

    private static boolean isIncDec(UnaryExpr u) {
        return switch (u.getOperator()) {
            case PREFIX_INCREMENT, PREFIX_DECREMENT, POSTFIX_INCREMENT, POSTFIX_DECREMENT -> true;
            default -> false;
        };
    }

    /** True for `x++;` or `x += 1;` used as a statement (or in a for-update). */
    private static boolean valueIsDiscarded(Node expr) {
        Node parent = expr.getParentNode().orElse(null);
        if (parent instanceof ExpressionStmt) return true;
        return parent instanceof ForStmt f && f.getUpdate().contains(expr);
    }
}