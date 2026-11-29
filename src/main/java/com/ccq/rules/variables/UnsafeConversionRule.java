package com.ccq.rules.variables;

import com.ccq.core.Category;
import com.ccq.core.Config;
import com.ccq.core.Defect;
import com.ccq.core.Rule;
import com.ccq.core.RuleIds;
import com.ccq.core.SourceFile;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.BodyDeclaration;
import com.github.javaparser.ast.expr.CastExpr;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.InstanceOfExpr;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.github.javaparser.ast.expr.NameExpr;
import com.github.javaparser.ast.stmt.CatchClause;
import com.github.javaparser.ast.stmt.TryStmt;
import com.github.javaparser.ast.type.Type;
import com.github.javaparser.resolution.types.ResolvedType;

import java.util.List;

/**
 * VAR-UNSAFE-CONVERSION: a cast that can lose data or fail at runtime.
 *  - narrowing number casts such as {@code (int) doubleValue} or {@code (byte) intValue}
 *  - casting an Object (or any parent type) to a more specific type with no
 *    instanceof check or ClassCastException handling.
 */
public class UnsafeConversionRule implements Rule {

    @Override
    public String getId() {
        return RuleIds.UNSAFE_CONVERSION;
    }

    @Override
    public Category getCategory() {
        return Category.VARIABLE;
    }

    @Override
    public void check(SourceFile file, Config config, List<Defect> defects) {
        if (file == null || defects == null || !file.isParsed()) return;

        file.getAst().ifPresent(cu -> {
            for (CastExpr cast : cu.findAll(CastExpr.class)) {
                Expression operand = unwrap(cast.getExpression());
                if (operand.isLiteralExpr()) continue; // (int) 3.9 is written on purpose

                Type target = cast.getType();
                if (target.isPrimitiveType()) {
                    checkPrimitiveCast(file, config, defects, cast, operand);
                } else if (target.isClassOrInterfaceType() || target.isArrayType()) {
                    checkReferenceCast(file, config, defects, cast, operand);
                }
            }
        });
    }

    private void checkPrimitiveCast(SourceFile file, Config config, List<Defect> defects,
                                    CastExpr cast, Expression operand) {
        String target = VarUtils.simpleTypeName(cast.getType());
        String source = VarUtils.inferType(operand);
        if (source == null) source = solverPrimitiveType(operand);

        if (VarUtils.isNumeric(source) && VarUtils.isNumeric(target)) {
            if (!VarUtils.isWideningOrSame(source, target)) {
                defects.add(defect(file, config, VarUtils.line(cast), VarUtils.column(cast),
                        "Casting " + source + " to " + target + " may lose data"
                                + " (the value can be cut off or overflow).",
                        "Check the value range before casting, or use Math.round() / "
                                + "Math.toIntExact() instead of a plain cast."));
            }
            return;
        }

        // (int) obj where obj is declared as Object: fails if obj is not an Integer.
        if (isDeclaredAsObject(operand) && !hasGuard(cast, operand)) {
            defects.add(defect(file, config, VarUtils.line(cast), VarUtils.column(cast),
                    "Casting an Object to " + target + " may fail at runtime.",
                    "Check with 'instanceof' before casting."));
        }
    }

    private void checkReferenceCast(SourceFile file, Config config, List<Defect> defects,
                                    CastExpr cast, Expression operand) {
        if (!isPossibleDowncast(cast, operand) || hasGuard(cast, operand)) return;

        defects.add(defect(file, config, VarUtils.line(cast), VarUtils.column(cast),
                "Cast to " + cast.getType().asString() + " is not checked and may throw ClassCastException.",
                "Check with 'instanceof " + cast.getType().asString() + "' before casting."));
    }

    // ---------- type knowledge ----------

    private boolean isPossibleDowncast(CastExpr cast, Expression operand) {
        if (isDeclaredAsObject(operand)) {
            return !"Object".equals(VarUtils.simpleTypeName(cast.getType()));
        }
        try {
            ResolvedType source = operand.calculateResolvedType();
            ResolvedType target = cast.getType().resolve();
            return source.isReferenceType() && target.isReferenceType()
                    && !target.isAssignableBy(source);
        } catch (RuntimeException | StackOverflowError e) {
            return false; // type could not be resolved: stay quiet
        }
    }

    private String solverPrimitiveType(Expression operand) {
        try {
            ResolvedType type = operand.calculateResolvedType();
            return type.isPrimitive() ? type.asPrimitive().describe().toLowerCase() : null;
        } catch (RuntimeException | StackOverflowError e) {
            return null;
        }
    }

    private boolean isDeclaredAsObject(Expression operand) {
        if (!(operand instanceof NameExpr name)) return false;
        Type declared = VarUtils.declaredTypeNode(name);
        return declared != null && "Object".equals(VarUtils.simpleTypeName(declared));
    }

    // ---------- guards ----------

    /** True when the code already checks the type (instanceof, getClass, isInstance, try/catch). */
    private boolean hasGuard(CastExpr cast, Expression operand) {
        String text = operand.toString();

        Node scope = cast;
        while (scope != null && !(scope instanceof BodyDeclaration<?>)) {
            if (scope instanceof TryStmt tryStmt && isInside(cast, tryStmt.getTryBlock())) {
                for (CatchClause c : tryStmt.getCatchClauses()) {
                    if (c.getParameter().getType().asString().contains("ClassCastException")) return true;
                }
            }
            scope = scope.getParentNode().orElse(null);
        }
        if (scope == null) return false;

        for (InstanceOfExpr check : scope.findAll(InstanceOfExpr.class)) {
            if (unwrap(check.getExpression()).toString().equals(text)) return true;
        }
        for (MethodCallExpr call : scope.findAll(MethodCallExpr.class)) {
            String name = call.getNameAsString();
            if (name.equals("getClass") && call.getScope().map(s -> s.toString().equals(text)).orElse(false)) {
                return true;
            }
            if (name.equals("isInstance")
                    && call.getArguments().stream().anyMatch(a -> a.toString().equals(text))) {
                return true;
            }
        }
        return false;
    }

    private boolean isInside(Node inner, Node outer) {
        Node n = inner;
        while (n != null) {
            if (n == outer) return true;
            n = n.getParentNode().orElse(null);
        }
        return false;
    }

    private Expression unwrap(Expression e) {
        Expression x = e;
        while (x.isEnclosedExpr()) x = x.asEnclosedExpr().getInner();
        return x;
    }
}