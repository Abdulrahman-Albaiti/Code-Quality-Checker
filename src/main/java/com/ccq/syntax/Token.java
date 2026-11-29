package com.ccq.syntax;

/**
 * One piece of Java source produced by JavaLexer.
 * Comments and whitespace never become tokens.
 */
public record Token(Type type, String text, int line, int column) {

    public enum Type {
        IDENTIFIER,   // names: x, count, String
        KEYWORD,      // reserved words: int, class, if, return, true, null
        NUMBER,       // 10, 3.5f, and also bad names like 2x
        STRING,       // "text"
        CHAR,         // 'a'
        SYMBOL        // ; { } ( ) [ ] = + -> ...
    }

    public boolean is(String value) {
        return text.equals(value);
    }

    public boolean isIdentifier() {
        return type == Type.IDENTIFIER;
    }

    public boolean isKeyword() {
        return type == Type.KEYWORD;
    }

    /** Column right after the last character of this token. */
    public int endColumn() {
        return column + text.length();
    }
}