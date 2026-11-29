package com.ccq.rules.variables;

import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.Parameter;
import com.github.javaparser.ast.body.VariableDeclarator;
import com.github.javaparser.ast.expr.*;
import com.github.javaparser.ast.stmt.*;
import com.github.javaparser.ast.type.PrimitiveType;
import com.github.javaparser.ast.type.Type;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Small helpers shared by the six variable rules (Member 3).
 * Everything here works on the AST only, so it also works when the
 * JavaParser symbol solver cannot resolve a type.
 */
final class VarUtils {

    private VarUtils() {
    }

    // ---------- positions ----------

    static int line(Node node) {
        return node.getBegin().map(p -> p.line).orElse(1);
    }

    static int column(Node node) {
        return node.getBegin().map(p -> p.column).orElse(1);
    }

    // ---------- primitive type helpers ----------

    private static final List<String> NUMERIC_ORDER =
            List.of("byte", "short", "int", "long", "float", "double");

    private static final Map<String, String> WRAPPERS = Map.of(
            "Byte", "byte", "Short", "short", "Integer", "int", "Long", "long",
            "Float", "float", "Double", "double", "Character", "char", "Boolean", "boolean");

    static boolean isNumeric(String t) {
        return t != null && (NUMERIC_ORDER.contains(t) || t.equals("char"));
    }

    static String unboxed(String wrapperName) {
        return WRAPPERS.get(wrapperName);
    }

    /** True when a value of type {@code from} can be assigned to {@code to} without a cast. */
    static boolean isWideningOrSame(String from, String to) {
        if (from.equals(to)) return true;
        if (!isNumeric(from) || !isNumeric(to)) return false;
        if (from.equals("char")) {
            return NUMERIC_ORDER.indexOf(to) >= NUMERIC_ORDER.indexOf("int");
        }
        if (to.equals("char")) return false;
        return NUMERIC_ORDER.indexOf(from) < NUMERIC_ORDER.indexOf(to);
    }

    /** Binary numeric promotion: byte/short/char become int, then the wider type wins. */
    static String promote(String a, String b) {
        if (!isNumeric(a) || !isNumeric(b)) return null;
        int ia = Math.max(NUMERIC_ORDER.indexOf(a), NUMERIC_ORDER.indexOf("int"));
        int ib = Math.max(NUMERIC_ORDER.indexOf(b), NUMERIC_ORDER.indexOf("int"));
        return NUMERIC_ORDER.get(Math.max(ia, ib));
    }

    /** "int", "double", "String", "Integer"... or null for var, arrays, generics, other classes. */
    static String simpleTypeName(Type type) {
        if (type == null || type.isVarType() || type.isUnknownType()) return null;
        if (type.isPrimitiveType()) {
            return ((PrimitiveType) type).getType().asString();
        }
        if (type.isClassOrInterfaceType()) {
            var t = type.asClassOrInterfaceType();
            if (t.getTypeArguments().isPresent()) return null;
            String n = t.getNameWithScope();
            if (n.equals("java.lang.String")) return "String";
            return n;
        }
        return null;
    }

    // ---------- type inference (syntactic, no symbol solver) ----------

    /**
     * Guesses the type of an expression. Returns one of the primitive names,
     * "String", "null", or null when it cannot tell.
     */
    static String inferType(Expression e) {
        if (e == null) return null;
        if (e.isEnclosedExpr()) return inferType(e.asEnclosedExpr().getInner());
        if (e.isIntegerLiteralExpr()) return "int";
        if (e.isLongLiteralExpr()) return "long";
        if (e.isDoubleLiteralExpr()) {
            String v = e.asDoubleLiteralExpr().getValue();
            return (v.endsWith("f") || v.endsWith("F")) ? "float" : "double";
        }
        if (e.isCharLiteralExpr()) return "char";
        if (e.isStringLiteralExpr() || e.isTextBlockLiteralExpr()) return "String";
        if (e.isBooleanLiteralExpr()) return "boolean";
        if (e.isNullLiteralExpr()) return "null";
        if (e.isCastExpr()) return simpleTypeName(e.asCastExpr().getType());
        if (e.isUnaryExpr()) {
            UnaryExpr u = e.asUnaryExpr();
            if (u.getOperator() == UnaryExpr.Operator.LOGICAL_COMPLEMENT) return "boolean";
            String inner = inferType(u.getExpression());
            return isNumeric(inner) ? promote(inner, "int") : null;
        }
        if (e.isBinaryExpr()) {
            BinaryExpr b = e.asBinaryExpr();
            switch (b.getOperator()) {
                case EQUALS: case NOT_EQUALS: case LESS: case LESS_EQUALS:
                case GREATER: case GREATER_EQUALS: case AND: case OR:
                    return "boolean";
                case PLUS: {
                    String l = inferType(b.getLeft());
                    String r = inferType(b.getRight());
                    if ("String".equals(l) || "String".equals(r)) return "String";
                    return promote(l, r);
                }
                case MINUS: case MULTIPLY: case DIVIDE: case REMAINDER:
                    return promote(inferType(b.getLeft()), inferType(b.getRight()));
                default:
                    return null;
            }
        }
        if (e.isConditionalExpr()) {
            String a = inferType(e.asConditionalExpr().getThenExpr());
            String b = inferType(e.asConditionalExpr().getElseExpr());
            return (a != null && a.equals(b)) ? a : null;
        }
        if (e.isNameExpr()) {
            return declaredTypeOf(e.asNameExpr());
        }
        return null;
    }

    /** Declared simple type of a local variable or parameter named by this expression. */
    static String declaredTypeOf(NameExpr name) {
        Type t = declaredTypeNode(name);
        return simpleTypeName(t);
    }

    /** Declared type node of the nearest local variable/parameter with this name. */
    static Type declaredTypeNode(NameExpr name) {
        String id = name.getNameAsString();
        Node child = name;
        Optional<Node> parent = name.getParentNode();
        while (parent.isPresent()) {
            Node p = parent.get();
            Type found = findDeclarationIn(p, child, id);
            if (found != null) return found;
            child = p;
            parent = p.getParentNode();
        }
        return null;
    }

    private static Type findDeclarationIn(Node scope, Node child, String id) {
        if (scope instanceof BlockStmt block) {
            for (Statement s : block.getStatements()) {
                if (s == child) break;
                if (s instanceof ExpressionStmt es && es.getExpression().isVariableDeclarationExpr()) {
                    for (VariableDeclarator v : es.getExpression().asVariableDeclarationExpr().getVariables()) {
                        if (v.getNameAsString().equals(id)) return v.getType();
                    }
                }
            }
        } else if (scope instanceof ForStmt fs) {
            for (Expression init : fs.getInitialization()) {
                if (init.isVariableDeclarationExpr()) {
                    for (VariableDeclarator v : init.asVariableDeclarationExpr().getVariables()) {
                        if (v.getNameAsString().equals(id)) return v.getType();
                    }
                }
            }
        } else if (scope instanceof ForEachStmt fe) {
            for (VariableDeclarator v : fe.getVariable().getVariables()) {
                if (v.getNameAsString().equals(id)) return v.getType();
            }
        } else if (scope instanceof com.github.javaparser.ast.body.CallableDeclaration<?> cd) {
            for (Parameter p : cd.getParameters()) {
                if (p.getNameAsString().equals(id)) return p.getType();
            }
        } else if (scope instanceof LambdaExpr le) {
            for (Parameter p : le.getParameters()) {
                if (p.getNameAsString().equals(id)) return p.getType();
            }
        } else if (scope instanceof CatchClause cc) {
            if (cc.getParameter().getNameAsString().equals(id)) return cc.getParameter().getType();
        }
        return null;
    }

    /** True for a literal like 10 or -5 (used to allow `byte b = 10;`). */
    static boolean isIntConstantFitting(Expression e, String target) {
        Expression x = e;
        while (x.isEnclosedExpr()) x = x.asEnclosedExpr().getInner();
        long value;
        try {
            if (x.isIntegerLiteralExpr()) {
                value = x.asIntegerLiteralExpr().asNumber().longValue();
            } else if (x.isCharLiteralExpr()) {
                value = x.asCharLiteralExpr().asChar();
            } else if (x.isUnaryExpr() && x.asUnaryExpr().getOperator() == UnaryExpr.Operator.MINUS
                    && x.asUnaryExpr().getExpression().isIntegerLiteralExpr()) {
                value = -x.asUnaryExpr().getExpression().asIntegerLiteralExpr().asNumber().longValue();
            } else {
                return false;
            }
        } catch (Exception ex) {
            return false;
        }
        return switch (target) {
            case "byte" -> value >= Byte.MIN_VALUE && value <= Byte.MAX_VALUE;
            case "short" -> value >= Short.MIN_VALUE && value <= Short.MAX_VALUE;
            case "char" -> value >= 0 && value <= Character.MAX_VALUE;
            default -> false;
        };
    }
}