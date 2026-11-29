package com.ccq.syntax;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Splits Java source text into tokens.
 * Strings, chars and comments are handled first, so a "{" inside "..." or
 * inside a comment is never counted as a real brace.
 * The lexer never throws: when a string, char or comment is not closed it
 * records a Problem and keeps going.
 */
public final class JavaLexer {

    public enum ProblemType { UNCLOSED_STRING, UNCLOSED_CHAR, UNCLOSED_TEXT_BLOCK, UNCLOSED_COMMENT }

    /** Something the lexer could not close. line/column point to where it started. */
    public record Problem(ProblemType type, int line, int column) {
    }

    /** Output of the lexer. */
    public record Result(List<Token> tokens, List<Problem> problems) {
    }

    public static final Set<String> KEYWORDS = Set.of(
            "abstract", "assert", "boolean", "break", "byte", "case", "catch", "char",
            "class", "const", "continue", "default", "do", "double", "else", "enum",
            "extends", "final", "finally", "float", "for", "goto", "if", "implements",
            "import", "instanceof", "int", "interface", "long", "native", "new",
            "package", "private", "protected", "public", "return", "short", "static",
            "strictfp", "super", "switch", "synchronized", "this", "throw", "throws",
            "transient", "try", "void", "volatile", "while",
            "true", "false", "null");

    public static final Set<String> PRIMITIVE_TYPES = Set.of(
            "int", "long", "short", "byte", "double", "float", "boolean", "char");

    public static final Set<String> MODIFIERS = Set.of(
            "public", "private", "protected", "static", "final", "abstract",
            "synchronized", "native", "transient", "volatile", "strictfp", "default");

    // Longest operators first, so "->" wins over "-".
    // ">>" is left out on purpose: in List<List<String>> it is two separate ">".
    private static final String[] OPERATORS = {
            "<<=", "...", "->", "::", "++", "--", "&&", "||", "==", "!=", "<=", ">=",
            "+=", "-=", "*=", "/=", "%=", "&=", "|=", "^=", "<<"
    };

    private final String src;
    private int pos = 0;
    private int line = 1;
    private int column = 1;
    private final List<Token> tokens = new ArrayList<>();
    private final List<Problem> problems = new ArrayList<>();

    private JavaLexer(String src) {
        this.src = src;
    }

    public static Result tokenize(String source) {
        JavaLexer lexer = new JavaLexer(source == null ? "" : source);
        lexer.run();
        return new Result(List.copyOf(lexer.tokens), List.copyOf(lexer.problems));
    }

    // ------------------------------------------------------------------

    private void run() {
        while (pos < src.length()) {
            char c = peek(0);

            if (Character.isWhitespace(c)) {
                advance();
            } else if (c == '/' && peek(1) == '/') {
                skipLineComment();
            } else if (c == '/' && peek(1) == '*') {
                skipBlockComment();
            } else if (c == '"' && peek(1) == '"' && peek(2) == '"') {
                readTextBlock();
            } else if (c == '"') {
                readQuoted('"', Token.Type.STRING, ProblemType.UNCLOSED_STRING);
            } else if (c == '\'') {
                readQuoted('\'', Token.Type.CHAR, ProblemType.UNCLOSED_CHAR);
            } else if (Character.isDigit(c) || (c == '.' && Character.isDigit(peek(1)))) {
                readNumber();
            } else if (Character.isJavaIdentifierStart(c)) {
                readWord();
            } else {
                readSymbol();
            }
        }
    }

    private void skipLineComment() {
        while (pos < src.length() && peek(0) != '\n' && peek(0) != '\r') {
            advance();
        }
    }

    private void skipBlockComment() {
        int startLine = line, startCol = column;
        advance(); // '/'
        advance(); // '*'
        while (pos < src.length()) {
            if (peek(0) == '*' && peek(1) == '/') {
                advance();
                advance();
                return;
            }
            advance();
        }
        problems.add(new Problem(ProblemType.UNCLOSED_COMMENT, startLine, startCol));
    }

    private void readTextBlock() {
        int startLine = line, startCol = column, start = pos;
        advance(); advance(); advance(); // opening """
        while (pos < src.length()) {
            if (peek(0) == '\\') {
                advance();
                if (pos < src.length()) advance();
            } else if (peek(0) == '"' && peek(1) == '"' && peek(2) == '"') {
                advance(); advance(); advance();
                tokens.add(new Token(Token.Type.STRING, src.substring(start, pos), startLine, startCol));
                return;
            } else {
                advance();
            }
        }
        problems.add(new Problem(ProblemType.UNCLOSED_TEXT_BLOCK, startLine, startCol));
    }

    /**
     * Reads "..." or '...'. Normal strings and chars must close on the same line.
     * If they do not, a problem is recorded and NO token is produced, so the
     * other syntax rules do not report extra errors for the same mistake.
     */
    private void readQuoted(char quote, Token.Type type, ProblemType problemType) {
        int startLine = line, startCol = column, start = pos;
        advance(); // opening quote
        while (pos < src.length()) {
            char c = peek(0);
            if (c == '\n' || c == '\r') {
                break;
            }
            if (c == '\\') {
                advance();
                if (pos < src.length() && peek(0) != '\n' && peek(0) != '\r') advance();
                continue;
            }
            advance();
            if (c == quote) {
                tokens.add(new Token(type, src.substring(start, pos), startLine, startCol));
                return;
            }
        }
        problems.add(new Problem(problemType, startLine, startCol));
    }

    /** Reads greedily, so "2x" becomes one NUMBER token (used to detect bad names). */
    private void readNumber() {
        int startLine = line, startCol = column, start = pos;
        while (pos < src.length()) {
            char c = peek(0);
            if (Character.isLetterOrDigit(c) || c == '_' || c == '$') {
                advance();
                // exponent sign: 1e-5, 2E+3 (but not inside hex like 0xE)
                if ((c == 'e' || c == 'E') && (peek(0) == '+' || peek(0) == '-')
                        && !src.substring(start, pos).toLowerCase().startsWith("0x")) {
                    advance();
                }
            } else if (c == '.' && Character.isDigit(peek(1))) {
                advance();
            } else if (c == '.' && pos > start && peek(1) != '.' && !Character.isJavaIdentifierStart(peek(1))) {
                advance(); // "1."
            } else {
                break;
            }
        }
        tokens.add(new Token(Token.Type.NUMBER, src.substring(start, pos), startLine, startCol));
    }

    private void readWord() {
        int startLine = line, startCol = column, start = pos;
        while (pos < src.length() && Character.isJavaIdentifierPart(peek(0))) {
            advance();
        }
        String word = src.substring(start, pos);
        Token.Type type = KEYWORDS.contains(word) ? Token.Type.KEYWORD : Token.Type.IDENTIFIER;
        tokens.add(new Token(type, word, startLine, startCol));
    }

    private void readSymbol() {
        int startLine = line, startCol = column;
        for (String op : OPERATORS) {
            if (src.startsWith(op, pos)) {
                for (int i = 0; i < op.length(); i++) advance();
                tokens.add(new Token(Token.Type.SYMBOL, op, startLine, startCol));
                return;
            }
        }
        char c = peek(0);
        advance();
        tokens.add(new Token(Token.Type.SYMBOL, String.valueOf(c), startLine, startCol));
    }

    // ------------------------------------------------------------------

    private char peek(int offset) {
        int i = pos + offset;
        return i < src.length() ? src.charAt(i) : '\0';
    }

    /** Moves one character forward and keeps line/column correct (handles \n, \r\n, \r). */
    private void advance() {
        char c = src.charAt(pos++);
        if (c == '\n' || (c == '\r' && peek(0) != '\n')) {
            line++;
            column = 1;
        } else if (c != '\r') {
            column++;
        }
    }
}