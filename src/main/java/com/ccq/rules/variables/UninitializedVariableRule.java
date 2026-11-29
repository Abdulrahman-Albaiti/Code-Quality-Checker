package com.ccq.rules.variables;

import com.ccq.core.Category;
import com.ccq.core.Config;
import com.ccq.core.Defect;
import com.ccq.core.Rule;
import com.ccq.core.RuleIds;
import com.ccq.core.SourceFile;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.ConstructorDeclaration;
import com.github.javaparser.ast.body.InitializerDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.body.VariableDeclarator;
import com.github.javaparser.ast.expr.AssignExpr;
import com.github.javaparser.ast.expr.BinaryExpr;
import com.github.javaparser.ast.expr.ConditionalExpr;
import com.github.javaparser.ast.expr.EnclosedExpr;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.LambdaExpr;
import com.github.javaparser.ast.expr.NameExpr;
import com.github.javaparser.ast.expr.ObjectCreationExpr;
import com.github.javaparser.ast.expr.SwitchExpr;
import com.github.javaparser.ast.expr.VariableDeclarationExpr;
import com.github.javaparser.ast.stmt.AssertStmt;
import com.github.javaparser.ast.stmt.BlockStmt;
import com.github.javaparser.ast.stmt.BreakStmt;
import com.github.javaparser.ast.stmt.CatchClause;
import com.github.javaparser.ast.stmt.ContinueStmt;
import com.github.javaparser.ast.stmt.DoStmt;
import com.github.javaparser.ast.stmt.ForEachStmt;
import com.github.javaparser.ast.stmt.ForStmt;
import com.github.javaparser.ast.stmt.IfStmt;
import com.github.javaparser.ast.stmt.LabeledStmt;
import com.github.javaparser.ast.stmt.LocalClassDeclarationStmt;
import com.github.javaparser.ast.stmt.LocalRecordDeclarationStmt;
import com.github.javaparser.ast.stmt.ReturnStmt;
import com.github.javaparser.ast.stmt.Statement;
import com.github.javaparser.ast.stmt.SwitchEntry;
import com.github.javaparser.ast.stmt.SwitchStmt;
import com.github.javaparser.ast.stmt.ThrowStmt;
import com.github.javaparser.ast.stmt.TryStmt;
import com.github.javaparser.ast.stmt.WhileStmt;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * VAR-UNINITIALIZED: a local variable declared without a value is read before
 * every path to that read has assigned it ("definite assignment", like javac).
 *
 * The analysis is deliberately lenient: whenever it is unsure it assumes the
 * variable was assigned, so it prefers missing a defect over a false alarm.
 */
public class UninitializedVariableRule implements Rule {

    @Override
    public String getId() {
        return RuleIds.UNINITIALIZED_VARIABLE;
    }

    @Override
    public Category getCategory() {
        return Category.VARIABLE;
    }

    @Override
    public void check(SourceFile file, Config config, List<Defect> defects) {
        if (file == null || defects == null || !file.isParsed()) return;

        file.getAst().ifPresent(cu -> {
            List<NameExpr> badReads = new ArrayList<>();
            analyzeAll(cu, badReads);
            for (NameExpr read : badReads) {
                defects.add(defect(file, config, VarUtils.line(read), VarUtils.column(read),
                        "Variable '" + read.getNameAsString()
                                + "' might be used before it is initialized.",
                        "Give '" + read.getNameAsString()
                                + "' a value when it is declared, or assign it on every path before this line."));
            }
        });
    }

    private void analyzeAll(CompilationUnit cu, List<NameExpr> badReads) {
        for (MethodDeclaration m : cu.findAll(MethodDeclaration.class)) {
            m.getBody().ifPresent(body -> new Flow(badReads).visit(body, new HashSet<>()));
        }
        for (ConstructorDeclaration c : cu.findAll(ConstructorDeclaration.class)) {
            new Flow(badReads).visit(c.getBody(), new HashSet<>());
        }
        for (InitializerDeclaration i : cu.findAll(InitializerDeclaration.class)) {
            new Flow(badReads).visit(i.getBody(), new HashSet<>());
        }
    }

    /**
     * Walks one method body in execution order.
     * The "state" is the set of tracked variable names that are definitely assigned;
     * null means "this point is not reachable" (after return, throw, break...).
     */
    private static final class Flow {

        private final List<NameExpr> badReads;
        /** Variables declared without a value that are currently in scope. */
        private final Map<String, VariableDeclarator> tracked = new HashMap<>();
        private final Set<VariableDeclarator> alreadyReported = new HashSet<>();
        /** One list per enclosing loop/switch: the states at each `break`. */
        private final Deque<List<Set<String>>> breakFrames = new ArrayDeque<>();

        Flow(List<NameExpr> badReads) {
            this.badReads = badReads;
        }

        Set<String> visit(Node node, Set<String> s) {
            if (s == null) return null;

            if (node instanceof BlockStmt block) {
                return scoped(() -> sequence(block.getStatements(), s));
            }
            if (node instanceof NameExpr name) {
                read(name, s);
                return s;
            }
            if (node instanceof VariableDeclarationExpr decl) {
                return declare(decl, s);
            }
            if (node instanceof AssignExpr assign) {
                return assign(assign, s);
            }
            if (node instanceof BinaryExpr bin
                    && (bin.getOperator() == BinaryExpr.Operator.AND
                    || bin.getOperator() == BinaryExpr.Operator.OR)) {
                Set<String> afterLeft = visit(bin.getLeft(), s);
                visit(bin.getRight(), copy(afterLeft)); // right side may not run
                return afterLeft;
            }
            if (node instanceof ConditionalExpr cond) {
                Set<String> afterCond = visit(cond.getCondition(), s);
                Set<String> a = visit(cond.getThenExpr(), copy(afterCond));
                Set<String> b = visit(cond.getElseExpr(), copy(afterCond));
                return join(a, b);
            }
            if (node instanceof EnclosedExpr enclosed) {
                return visit(enclosed.getInner(), s);
            }
            if (node instanceof LambdaExpr lambda) {
                scoped(() -> visit(lambda.getBody(), copy(s)));
                return s;
            }
            if (node instanceof ObjectCreationExpr creation) {
                Set<String> state = s;
                if (creation.getScope().isPresent()) state = visit(creation.getScope().get(), state);
                for (Expression arg : creation.getArguments()) state = visit(arg, state);
                return state; // anonymous class body is analysed on its own
            }
            if (node instanceof SwitchExpr sw) {
                Set<String> afterSelector = visit(sw.getSelector(), s);
                for (SwitchEntry entry : sw.getEntries()) {
                    Set<String> st = copy(afterSelector);
                    for (Statement stmt : entry.getStatements()) st = visit(stmt, st);
                }
                return afterSelector;
            }
            if (node instanceof Statement stmt) {
                return visitStatement(stmt, s);
            }
            return children(node, s);
        }

        // ---------- statements ----------

        private Set<String> visitStatement(Statement stmt, Set<String> s) {
            if (stmt instanceof IfStmt ifStmt) {
                Set<String> afterCond = visit(ifStmt.getCondition(), s);
                Set<String> thenState = visit(ifStmt.getThenStmt(), copy(afterCond));
                Set<String> elseState = ifStmt.getElseStmt().isPresent()
                        ? visit(ifStmt.getElseStmt().get(), copy(afterCond))
                        : afterCond;
                return join(thenState, elseState);
            }
            if (stmt instanceof WhileStmt loop) {
                Set<String> afterCond = visit(loop.getCondition(), s);
                breakFrames.push(new ArrayList<>());
                visit(loop.getBody(), copy(afterCond));
                List<Set<String>> breaks = breakFrames.pop();
                return isTrue(loop.getCondition()) ? joinAll(breaks) : afterCond;
            }
            if (stmt instanceof DoStmt loop) {
                breakFrames.push(new ArrayList<>());
                Set<String> afterBody = visit(loop.getBody(), s);
                List<Set<String>> breaks = breakFrames.pop();
                Set<String> afterCond = afterBody == null ? null : visit(loop.getCondition(), afterBody);
                List<Set<String>> all = new ArrayList<>(breaks);
                all.add(afterCond);
                return joinAll(all);
            }
            if (stmt instanceof ForStmt loop) {
                return scoped(() -> {
                    Set<String> state = s;
                    for (Expression init : loop.getInitialization()) state = visit(init, state);
                    if (loop.getCompare().isPresent()) state = visit(loop.getCompare().get(), state);
                    boolean infinite = loop.getCompare().isEmpty() || isTrue(loop.getCompare().get());
                    breakFrames.push(new ArrayList<>());
                    Set<String> afterBody = visit(loop.getBody(), copy(state));
                    for (Expression update : loop.getUpdate()) afterBody = visit(update, afterBody);
                    List<Set<String>> breaks = breakFrames.pop();
                    return infinite ? joinAll(breaks) : state;
                });
            }
            if (stmt instanceof ForEachStmt loop) {
                return scoped(() -> {
                    Set<String> state = visit(loop.getIterable(), s);
                    for (VariableDeclarator v : loop.getVariable().getVariables()) {
                        tracked.remove(v.getNameAsString());
                    }
                    breakFrames.push(new ArrayList<>());
                    visit(loop.getBody(), copy(state));
                    breakFrames.pop();
                    return state;
                });
            }
            if (stmt instanceof SwitchStmt sw) {
                return switchStatement(sw, s);
            }
            if (stmt instanceof TryStmt tryStmt) {
                return tryStatement(tryStmt, s);
            }
            if (stmt instanceof BreakStmt br) {
                if (br.getLabel().isEmpty() && !breakFrames.isEmpty()) {
                    breakFrames.peek().add(copy(s));
                }
                return null;
            }
            if (stmt instanceof ContinueStmt) {
                return null;
            }
            if (stmt instanceof ReturnStmt ret) {
                if (ret.getExpression().isPresent()) visit(ret.getExpression().get(), s);
                return null;
            }
            if (stmt instanceof ThrowStmt thr) {
                visit(thr.getExpression(), s);
                return null;
            }
            if (stmt instanceof LabeledStmt labeled) {
                return visit(labeled.getStatement(), s);
            }
            if (stmt instanceof AssertStmt assertStmt) {
                visit(assertStmt.getCheck(), copy(s)); // assertions may be disabled
                return s;
            }
            if (stmt instanceof LocalClassDeclarationStmt || stmt instanceof LocalRecordDeclarationStmt) {
                return s;
            }
            return children(stmt, s);
        }

        private Set<String> switchStatement(SwitchStmt sw, Set<String> s) {
            Set<String> afterSelector = visit(sw.getSelector(), s);
            boolean hasDefault = sw.getEntries().stream().anyMatch(e -> e.getLabels().isEmpty());
            breakFrames.push(new ArrayList<>());
            List<Set<String>> outcomes = new ArrayList<>();

            scoped(() -> {
                List<SwitchEntry> entries = sw.getEntries();
                for (int i = 0; i < entries.size(); i++) {
                    SwitchEntry entry = entries.get(i);
                    Set<String> st = copy(afterSelector);
                    for (Statement stmt : entry.getStatements()) st = visit(stmt, st);
                    boolean arrowStyle = entry.getType() != SwitchEntry.Type.STATEMENT_GROUP;
                    boolean last = i == entries.size() - 1;
                    if (st != null && (arrowStyle || last)) outcomes.add(st);
                }
                return null;
            });

            outcomes.addAll(breakFrames.pop());
            if (!hasDefault) outcomes.add(copy(afterSelector));
            return joinAll(outcomes);
        }

        private Set<String> tryStatement(TryStmt tryStmt, Set<String> s) {
            Set<String> before = copy(s);
            return scoped(() -> {
                Set<String> state = s;
                for (Expression resource : tryStmt.getResources()) state = visit(resource, state);
                List<Set<String>> outcomes = new ArrayList<>();
                outcomes.add(visit(tryStmt.getTryBlock(), state));
                for (CatchClause c : tryStmt.getCatchClauses()) {
                    outcomes.add(visit(c.getBody(), copy(before)));
                }
                Set<String> normal = joinAll(outcomes);

                if (tryStmt.getFinallyBlock().isPresent()) {
                    Set<String> fin = visit(tryStmt.getFinallyBlock().get(), copy(before));
                    if (fin == null || normal == null) return null;
                    normal.addAll(fin);
                }
                return normal;
            });
        }

        // ---------- expressions ----------

        private Set<String> declare(VariableDeclarationExpr decl, Set<String> s) {
            Set<String> state = s;
            for (VariableDeclarator v : decl.getVariables()) {
                String name = v.getNameAsString();
                if (v.getInitializer().isPresent()) {
                    state = visit(v.getInitializer().get(), state);
                    tracked.remove(name);
                } else {
                    tracked.put(name, v);
                    state.remove(name);
                }
            }
            return state;
        }

        private Set<String> assign(AssignExpr assign, Set<String> s) {
            Expression target = assign.getTarget();
            while (target.isEnclosedExpr()) target = target.asEnclosedExpr().getInner();

            if (target instanceof NameExpr name) {
                if (assign.getOperator() != AssignExpr.Operator.ASSIGN) {
                    read(name, s); // x += 1 reads x first
                }
                Set<String> state = visit(assign.getValue(), s);
                if (state != null) state.add(name.getNameAsString());
                return state;
            }
            Set<String> state = visit(assign.getTarget(), s);
            return visit(assign.getValue(), state);
        }

        private void read(NameExpr name, Set<String> s) {
            VariableDeclarator declared = tracked.get(name.getNameAsString());
            if (declared != null && !s.contains(name.getNameAsString())
                    && alreadyReported.add(declared)) {
                badReads.add(name);
            }
        }

        private Set<String> children(Node node, Set<String> s) {
            Set<String> state = s;
            for (Node child : node.getChildNodes()) {
                state = visit(child, state);
                if (state == null) return null;
            }
            return state;
        }

        // ---------- helpers ----------

        /** Runs the action, then forgets variables that were declared inside it. */
        private Set<String> scoped(java.util.function.Supplier<Set<String>> action) {
            Set<String> before = new HashSet<>(tracked.keySet());
            Set<String> result = action.get();
            tracked.keySet().retainAll(before);
            return result;
        }

        private Set<String> sequence(List<Statement> statements, Set<String> s) {
            Set<String> state = s;
            for (Statement stmt : statements) {
                state = visit(stmt, state);
                if (state == null) return null;
            }
            return state;
        }

        private static boolean isTrue(Expression e) {
            Expression x = e;
            while (x.isEnclosedExpr()) x = x.asEnclosedExpr().getInner();
            return x.isBooleanLiteralExpr() && x.asBooleanLiteralExpr().getValue();
        }

        private static Set<String> copy(Set<String> s) {
            return s == null ? null : new HashSet<>(s);
        }

        private static Set<String> join(Set<String> a, Set<String> b) {
            if (a == null) return copy(b);
            if (b == null) return copy(a);
            Set<String> result = new HashSet<>(a);
            result.retainAll(b);
            return result;
        }

        private static Set<String> joinAll(List<Set<String>> states) {
            Set<String> result = null;
            boolean any = false;
            for (Set<String> st : states) {
                if (st == null) continue;
                result = any ? join(result, st) : copy(st);
                any = true;
            }
            return result;
        }
    }
}