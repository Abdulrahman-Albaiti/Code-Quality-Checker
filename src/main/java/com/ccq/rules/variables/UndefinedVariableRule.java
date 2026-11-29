package com.ccq.rules.variables;

import com.ccq.core.Category;
import com.ccq.core.Config;
import com.ccq.core.Defect;
import com.ccq.core.Rule;
import com.ccq.core.RuleIds;
import com.ccq.core.SourceFile;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.ImportDeclaration;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.BodyDeclaration;
import com.github.javaparser.ast.body.CallableDeclaration;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.EnumConstantDeclaration;
import com.github.javaparser.ast.body.EnumDeclaration;
import com.github.javaparser.ast.body.FieldDeclaration;
import com.github.javaparser.ast.body.Parameter;
import com.github.javaparser.ast.body.RecordDeclaration;
import com.github.javaparser.ast.body.TypeDeclaration;
import com.github.javaparser.ast.body.VariableDeclarator;
import com.github.javaparser.ast.expr.AnnotationExpr;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.FieldAccessExpr;
import com.github.javaparser.ast.expr.LambdaExpr;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.github.javaparser.ast.expr.NameExpr;
import com.github.javaparser.ast.expr.ObjectCreationExpr;
import com.github.javaparser.ast.expr.SwitchExpr;
import com.github.javaparser.ast.expr.TypePatternExpr;
import com.github.javaparser.ast.expr.VariableDeclarationExpr;
import com.github.javaparser.ast.stmt.BlockStmt;
import com.github.javaparser.ast.stmt.CatchClause;
import com.github.javaparser.ast.stmt.ExpressionStmt;
import com.github.javaparser.ast.stmt.ForEachStmt;
import com.github.javaparser.ast.stmt.ForStmt;
import com.github.javaparser.ast.stmt.Statement;
import com.github.javaparser.ast.stmt.SwitchEntry;
import com.github.javaparser.ast.stmt.SwitchStmt;
import com.github.javaparser.ast.stmt.TryStmt;
import com.github.javaparser.ast.type.ClassOrInterfaceType;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * VAR-UNDEFINED: a name is used as a variable but no declaration is visible.
 *
 * The rule walks up from every name looking for a declaration (local, parameter,
 * field, enum constant, record component, lambda/catch/pattern variable).
 * To avoid false alarms it stays silent when the name could come from somewhere
 * it cannot see: a superclass or interface from another file, a wildcard static
 * import, a package name, or a class name.
 */
public class UndefinedVariableRule implements Rule {

    private static final Set<String> PACKAGE_ROOTS =
            Set.of("java", "javax", "jakarta", "org", "com", "net", "io", "jdk", "sun");

    @Override
    public String getId() {
        return RuleIds.UNDEFINED_VARIABLE;
    }

    @Override
    public Category getCategory() {
        return Category.VARIABLE;
    }

    @Override
    public void check(SourceFile file, Config config, List<Defect> defects) {
        if (file == null || defects == null || !file.isParsed()) return;

        file.getAst().ifPresent(cu -> {
            boolean wildcardStaticImport = cu.getImports().stream()
                    .anyMatch(i -> i.isStatic() && i.isAsterisk());
            if (wildcardStaticImport) return; // names may come from anywhere

            Set<String> staticNames = new HashSet<>();
            for (ImportDeclaration imp : cu.getImports()) {
                if (imp.isStatic() && !imp.isAsterisk()) {
                    staticNames.add(imp.getName().getIdentifier());
                }
            }
            String packageRoot = cu.getPackageDeclaration()
                    .map(p -> p.getNameAsString().split("\\.")[0]).orElse(null);

            for (NameExpr use : cu.findAll(NameExpr.class)) {
                String id = use.getNameAsString();
                if (staticNames.contains(id)) continue;
                if (looksLikeTypeOrPackage(use, id, packageRoot)) continue;
                if (isSwitchLabel(use) || insideAnnotation(use)) continue;
                if (isVisible(use, id, cu)) continue;

                defects.add(defect(file, config, VarUtils.line(use), VarUtils.column(use),
                        "Variable '" + id + "' is used but is not defined.",
                        "Declare '" + id + "' before using it, or fix a spelling mistake."));
            }
        });
    }

    // ---------- things that are not variables ----------

    private boolean looksLikeTypeOrPackage(NameExpr use, String id, String packageRoot) {
        boolean usedAsQualifier = use.getParentNode()
                .map(p -> (p instanceof FieldAccessExpr fa && fa.getScope() == use)
                        || (p instanceof MethodCallExpr mc && mc.getScope().orElse(null) == use))
                .orElse(false);

        if (usedAsQualifier && (PACKAGE_ROOTS.contains(id) || id.equals(packageRoot))) {
            return true; // java.util.List.of(...)
        }
        if (Character.isUpperCase(id.charAt(0))) {
            boolean hasLowercase = id.chars().anyMatch(Character::isLowerCase);
            // Math, String, Collections ... are class names. Only ALL_CAPS names that are
            // not used as a qualifier are treated as constants and checked.
            return hasLowercase || usedAsQualifier;
        }
        return false;
    }

    private boolean isSwitchLabel(NameExpr use) {
        return use.getParentNode().map(p -> p instanceof SwitchEntry se && se.getLabels().contains(use))
                .orElse(false); // case RED:
    }

    private boolean insideAnnotation(NameExpr use) {
        Node p = use.getParentNode().orElse(null);
        while (p != null) {
            if (p instanceof AnnotationExpr) return true;
            p = p.getParentNode().orElse(null);
        }
        return false;
    }

    // ---------- scope walk ----------

    /** True if a declaration is visible, or if we cannot be sure (then we stay quiet). */
    private boolean isVisible(NameExpr use, String id, CompilationUnit cu) {
        Node child = use;
        Node current = use.getParentNode().orElse(null);
        boolean patternsCollected = false;

        while (current != null) {
            if (current instanceof BlockStmt block) {
                if (declaredBefore(block.getStatements(), child, id)) return true;
            } else if (current instanceof SwitchStmt sw) {
                for (SwitchEntry entry : sw.getEntries()) {
                    if (declaredAnywhere(entry.getStatements(), id)) return true;
                }
            } else if (current instanceof SwitchExpr sw) {
                for (SwitchEntry entry : sw.getEntries()) {
                    if (declaredAnywhere(entry.getStatements(), id)) return true;
                }
            } else if (current instanceof ForStmt forStmt) {
                for (Expression init : forStmt.getInitialization()) {
                    if (declares(init, id)) return true;
                }
            } else if (current instanceof ForEachStmt forEach) {
                if (declares(forEach.getVariable(), id)) return true;
            } else if (current instanceof TryStmt tryStmt) {
                for (Expression resource : tryStmt.getResources()) {
                    if (declares(resource, id)) return true;
                }
            } else if (current instanceof CatchClause catchClause) {
                if (catchClause.getParameter().getNameAsString().equals(id)) return true;
            } else if (current instanceof LambdaExpr lambda) {
                if (hasParameter(lambda.getParameters(), id)) return true;
            } else if (current instanceof CallableDeclaration<?> callable) {
                if (hasParameter(callable.getParameters(), id)) return true;
            } else if (current instanceof ObjectCreationExpr creation
                    && child instanceof BodyDeclaration<?>
                    && creation.getAnonymousClassBody().isPresent()
                    && creation.getAnonymousClassBody().get().contains(child)) {
                for (BodyDeclaration<?> member : creation.getAnonymousClassBody().get()) {
                    if (member instanceof FieldDeclaration f && declaresField(f, id)) return true;
                }
                if (superTypeMayProvide(creation.getType(), id, cu, new HashSet<>())) return true;
            } else if (current instanceof TypeDeclaration<?> type) {
                if (typeProvides(type, id, cu, new HashSet<>())) return true;
            }

            if (!patternsCollected && current instanceof BodyDeclaration<?> body) {
                patternsCollected = true;
                for (TypePatternExpr pattern : body.findAll(TypePatternExpr.class)) {
                    if (pattern.getNameAsString().equals(id)) return true; // x instanceof Foo f
                }
            }

            child = current;
            current = current.getParentNode().orElse(null);
        }
        return false;
    }

    private boolean declaredBefore(List<Statement> statements, Node child, String id) {
        for (Statement s : statements) {
            if (declaresInStatement(s, id)) return true;
            if (s == child) break; // the statement that contains the use counts too
        }
        return false;
    }

    private boolean declaredAnywhere(List<Statement> statements, String id) {
        for (Statement s : statements) {
            if (declaresInStatement(s, id)) return true;
        }
        return false;
    }

    private boolean declaresInStatement(Statement s, String id) {
        return s instanceof ExpressionStmt es && declares(es.getExpression(), id);
    }

    private boolean declares(Expression e, String id) {
        if (!(e instanceof VariableDeclarationExpr vde)) return false;
        for (VariableDeclarator v : vde.getVariables()) {
            if (v.getNameAsString().equals(id)) return true;
        }
        return false;
    }

    private boolean hasParameter(List<Parameter> parameters, String id) {
        for (Parameter p : parameters) {
            if (p.getNameAsString().equals(id)) return true;
        }
        return false;
    }

    private boolean declaresField(FieldDeclaration field, String id) {
        for (VariableDeclarator v : field.getVariables()) {
            if (v.getNameAsString().equals(id)) return true;
        }
        return false;
    }

    // ---------- class members and inheritance ----------

    private boolean typeProvides(TypeDeclaration<?> type, String id, CompilationUnit cu, Set<String> visited) {
        if (!visited.add(type.getNameAsString())) return false;

        for (FieldDeclaration f : type.getFields()) {
            if (declaresField(f, id)) return true;
        }
        if (type instanceof EnumDeclaration en) {
            for (EnumConstantDeclaration c : en.getEntries()) {
                if (c.getNameAsString().equals(id)) return true;
            }
        }
        if (type instanceof RecordDeclaration rec && hasParameter(rec.getParameters(), id)) {
            return true;
        }

        List<ClassOrInterfaceType> parents = new java.util.ArrayList<>();
        if (type instanceof ClassOrInterfaceDeclaration c) {
            parents.addAll(c.getExtendedTypes());
            parents.addAll(c.getImplementedTypes());
        } else if (type instanceof EnumDeclaration en) {
            parents.addAll(en.getImplementedTypes());
        } else if (type instanceof RecordDeclaration rec) {
            parents.addAll(rec.getImplementedTypes());
        }
        for (ClassOrInterfaceType parent : parents) {
            if (superTypeMayProvide(parent, id, cu, visited)) return true;
        }
        return false;
    }

    /** A parent type from another file might declare the name, so we cannot say it is undefined. */
    private boolean superTypeMayProvide(ClassOrInterfaceType parent, String id,
                                        CompilationUnit cu, Set<String> visited) {
        String parentName = parent.getNameAsString();
        for (TypeDeclaration<?> candidate : cu.findAll(TypeDeclaration.class)) {
            if (candidate.getNameAsString().equals(parentName)) {
                return typeProvides(candidate, id, cu, visited);
            }
        }
        return true; // declared elsewhere: unknown
    }
}