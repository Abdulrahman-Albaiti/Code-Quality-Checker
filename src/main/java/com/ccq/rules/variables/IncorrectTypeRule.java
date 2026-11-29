package com.ccq.rules.variables;

import com.ccq.core.Category;
import com.ccq.core.Config;
import com.ccq.core.Defect;
import com.ccq.core.Rule;
import com.ccq.core.RuleIds;
import com.ccq.core.SourceFile;
import com.github.javaparser.ast.body.VariableDeclarator;
import com.github.javaparser.ast.expr.AssignExpr;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.NameExpr;

import java.util.List;
import java.util.Set;

/**
 * VAR-INCORRECT-TYPE: a value of the wrong type is stored in a variable,
 * for example {@code int x = "abc";} or {@code String s = 5;}.
 * Only cases where both types can be known from the code itself are checked.
 */
public class IncorrectTypeRule implements Rule {

    private static final Set<String> PRIMITIVES =
            Set.of("byte", "short", "int", "long", "float", "double", "char", "boolean");

    @Override
    public String getId() {
        return RuleIds.INCORRECT_TYPE;
    }

    @Override
    public Category getCategory() {
        return Category.VARIABLE;
    }

    @Override
    public void check(SourceFile file, Config config, List<Defect> defects) {
        if (file == null || defects == null || !file.isParsed()) return;

        file.getAst().ifPresent(cu -> {
            for (VariableDeclarator v : cu.findAll(VariableDeclarator.class)) {
                if (v.getInitializer().isEmpty()) continue;
                String target = VarUtils.simpleTypeName(v.getType());
                report(file, config, defects, v.getNameAsString(), target,
                        v.getInitializer().get(), v);
            }
            for (AssignExpr a : cu.findAll(AssignExpr.class)) {
                if (a.getOperator() != AssignExpr.Operator.ASSIGN) continue;
                if (!(a.getTarget() instanceof NameExpr name)) continue;
                String target = VarUtils.declaredTypeOf(name);
                report(file, config, defects, name.getNameAsString(), target, a.getValue(), a);
            }
        });
    }

    private void report(SourceFile file, Config config, List<Defect> defects,
                        String variable, String target, Expression value,
                        com.github.javaparser.ast.Node where) {
        if (target == null) return;
        String source = VarUtils.inferType(value);
        String problem = incompatibility(target, source, value);
        if (problem == null) return;

        defects.add(defect(file, config, VarUtils.line(where), VarUtils.column(where),
                "Variable '" + variable + "' has type " + target + " but " + problem + ".",
                "Change the type of '" + variable + "' or change the value so that it is a "
                        + target + "."));
    }

    /** Returns a short description of the problem, or null when the assignment is fine or unknown. */
    private String incompatibility(String target, String source, Expression value) {
        if (source == null) return null;

        if (target.equals("String")) {
            if (source.equals("String") || source.equals("null")) return null;
            return "the value is a " + source;
        }

        boolean targetIsPrimitive = PRIMITIVES.contains(target);
        String prim = targetIsPrimitive ? target : VarUtils.unboxed(target);
        if (prim == null) return null; // some other class: not checked

        if (source.equals("null")) {
            return targetIsPrimitive ? "null cannot be stored in a primitive" : null;
        }
        if (source.equals("String")) return "the value is a String";
        if (prim.equals("boolean")) {
            return source.equals("boolean") ? null : "the value is a " + source;
        }
        if (source.equals("boolean")) return "the value is a boolean";

        // Both sides are numbers (or char).
        boolean smallConstant = (prim.equals("byte") || prim.equals("short") || prim.equals("char"))
                && VarUtils.isIntConstantFitting(value, prim);
        if (targetIsPrimitive) {
            if (VarUtils.isWideningOrSame(source, prim) || smallConstant) return null;
            return "the value is a " + source + " and converting it may lose data";
        }
        if (source.equals(prim) || smallConstant) return null;
        return "the value is a " + source;
    }
}