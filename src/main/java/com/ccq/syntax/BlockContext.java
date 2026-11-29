package com.ccq.syntax;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Set;

/**
 * For every token, tells WHERE it is:
 *  - CODE           : inside a method body, constructor, lambda, static block ...
 *  - CLASS_BODY     : directly inside a class / interface / record body
 *  - ENUM_CONSTANTS : inside an enum, before the first ';' (RED, GREEN, BLUE)
 *  - INITIALIZER    : inside an array initializer {1, 2, 3}
 * and how many ( or [ are open inside that block.
 *
 * The missing-semicolon and invalid-method rules use this to avoid false alarms.
 */
public final class BlockContext {

    public enum Kind { TOP_LEVEL, CLASS_BODY, ENUM_CONSTANTS, CODE, INITIALIZER }

    private static final Set<String> TYPE_KEYWORDS = Set.of("class", "interface", "enum");

    private final Kind[] kind;
    private final int[] nesting;        // open ( and [ inside the current block
    private final String[] typeName;    // name of the enclosing class (for constructors)

    private BlockContext(int size) {
        kind = new Kind[size];
        nesting = new int[size];
        typeName = new String[size];
    }

    public Kind kindAt(int i) {
        return kind[i];
    }

    public int nestingAt(int i) {
        return nesting[i];
    }

    public String typeNameAt(int i) {
        return typeName[i];
    }

    private static final class Frame {
        Kind kind;
        final String typeName;
        int nesting;

        Frame(Kind kind, String typeName) {
            this.kind = kind;
            this.typeName = typeName;
        }
    }

    public static BlockContext of(List<Token> tokens) {
        BlockContext ctx = new BlockContext(tokens.size());
        Deque<Frame> stack = new ArrayDeque<>();
        stack.push(new Frame(Kind.TOP_LEVEL, null));

        String pendingType = null;   // "class", "enum", ... seen but its '{' not reached yet
        String pendingName = null;

        for (int i = 0; i < tokens.size(); i++) {
            Token t = tokens.get(i);
            Token prev = i > 0 ? tokens.get(i - 1) : null;
            Frame top = stack.peek();

            // --- detect "class Foo", "enum Color", "record Point" ---
            boolean afterDot = prev != null && prev.is(".");
            if (t.isKeyword() && TYPE_KEYWORDS.contains(t.text()) && !afterDot) {
                pendingType = t.text();
                pendingName = null;
            } else if (t.isIdentifier() && t.is("record") && !afterDot && i + 1 < tokens.size()
                    && tokens.get(i + 1).isIdentifier() && top.nesting == 0) {
                pendingType = "record";
                pendingName = null;
            } else if (pendingType != null && pendingName == null && t.isIdentifier()) {
                pendingName = t.text();
            }

            // a closing ) or ] belongs to the outer level, same as its opening ( or [
            if (t.is(")") || t.is("]")) {
                top.nesting = Math.max(0, top.nesting - 1);
            }

            // record the position of this token BEFORE it changes the stack
            ctx.kind[i] = top.kind;
            ctx.nesting[i] = top.nesting;
            ctx.typeName[i] = top.typeName;

            if (t.type() != Token.Type.SYMBOL) continue;

            switch (t.text()) {
                case "(", "[" -> top.nesting++;
                case ";" -> {
                    if (top.kind == Kind.ENUM_CONSTANTS && top.nesting == 0) {
                        top.kind = Kind.CLASS_BODY; // enum constants finished
                    }
                    if (top.nesting == 0) pendingType = null;
                }
                case "{" -> {
                    Kind newKind;
                    String name = top.typeName;
                    if (pendingType != null && top.nesting == 0 || pendingType != null && pendingName != null) {
                        newKind = pendingType.equals("enum") ? Kind.ENUM_CONSTANTS : Kind.CLASS_BODY;
                        name = pendingName;
                        pendingType = null;
                    } else if (isInitializerStart(prev, top)) {
                        newKind = Kind.INITIALIZER;
                    } else if (top.kind == Kind.ENUM_CONSTANTS && top.nesting == 0) {
                        newKind = Kind.CLASS_BODY; // RED { ... } constant with a body
                    } else {
                        newKind = Kind.CODE;
                    }
                    stack.push(new Frame(newKind, name));
                }
                case "}" -> {
                    if (stack.size() > 1) stack.pop();
                }
                default -> { }
            }
        }
        return ctx;
    }

    /** "= {", "] {", "{ {" inside an initializer, ", {" inside an initializer, "@Ann({" */
    private static boolean isInitializerStart(Token prev, Frame top) {
        if (prev == null) return false;
        if (prev.is("=") || prev.is("]")) return true;
        if (top.kind == Kind.INITIALIZER && (prev.is("{") || prev.is(","))) return true;
        return prev.is("(") && top.nesting > 0;
    }
}