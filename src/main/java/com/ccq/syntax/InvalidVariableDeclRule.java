package com.ccq.syntax;

import com.ccq.core.Category;
import com.ccq.core.Config;
import com.ccq.core.Defect;
import com.ccq.core.Rule;
import com.ccq.core.RuleIds;
import com.ccq.core.SourceFile;

import java.util.List;
import java.util.Set;

/**
 * Rule 7: invalid variable name in a declaration.
 *   int 2x = 5;        -> name starts with a digit
 *   int class = 5;     -> name is a reserved keyword
 *   String null;       -> name is a literal
 * Pattern searched:  TYPE  NAME  followed by  = ; , ) :
 */
public class InvalidVariableDeclRule implements Rule {

    /** Tokens that can come right after a variable name in a declaration. */
    private static final Set<String> AFTER_NAME = Set.of("=", ";", ",", ")", ":");

    /** Tokens that can come right before a declaration's type. */
    private static final Set<String> BEFORE_TYPE = Set.of(";", "{", "}", "(", ",", ">");

    @Override
    public String getId() {
        return RuleIds.INVALID_VARIABLE_DECL;
    }

    @Override
    public Category getCategory() {
        return Category.SYNTAX;
    }

    @Override
    public void check(SourceFile file, Config config, List<Defect> defects) {
        List<Token> tokens = JavaLexer.tokenize(file.getContent()).tokens();

        for (int i = 0; i < tokens.size(); i++) {
            int nameIndex = endOfType(tokens, i);
            if (nameIndex < 0 || nameIndex + 1 >= tokens.size()) continue;
            if (!typeCanStartHere(tokens, i)) continue;

            Token name = tokens.get(nameIndex);
            Token after = tokens.get(nameIndex + 1);
            if (!AFTER_NAME.contains(after.text())) continue;

            String problem = describeBadName(name);
            if (problem == null) continue;

            defects.add(defect(file, config, name.line(), name.column(),
                    "Invalid variable name '" + name.text() + "': " + problem,
                    "Use a valid identifier: start with a letter, '_' or '$', and do not use Java keywords "
                            + "(e.g. 'value2' instead of '2value', 'clazz' instead of 'class')."));
            i = nameIndex;
        }
    }

    /** null = the name is fine. Otherwise the reason why it is not. */
    private static String describeBadName(Token name) {
        if (name.type() == Token.Type.NUMBER) {
            return "a variable name cannot start with a digit.";
        }
        if (name.isKeyword() && !name.is("this")) {   // "Foo this" is a legal receiver parameter
            return "'" + name.text() + "' is a reserved word in Java.";
        }
        return null;
    }

    /**
     * If a type starts at index i (int, String, List<String>, int[] ...),
     * returns the index of the token right after the type (where the name should be).
     * Returns -1 if no type starts here.
     */
    private static int endOfType(List<Token> tokens, int i) {
        Token t = tokens.get(i);
        boolean primitive = t.isKeyword() && JavaLexer.PRIMITIVE_TYPES.contains(t.text());
        boolean classType = t.isIdentifier()
                && (Character.isUpperCase(t.text().charAt(0)) || t.is("var"));
        if (!primitive && !classType) return -1;

        int j = i + 1;
        // qualified name: java.util.List
        while (classType && j + 1 < tokens.size() && tokens.get(j).is(".") && tokens.get(j + 1).isIdentifier()) {
            j += 2;
        }
        // generics: List<String>, Map<String, List<Integer>>
        if (classType && j < tokens.size() && tokens.get(j).is("<")) {
            int depth = 0;
            for (; j < tokens.size(); j++) {
                Token g = tokens.get(j);
                if (g.is("<")) depth++;
                else if (g.is(">")) depth--;
                else if (!(g.isIdentifier() || g.is(",") || g.is("?") || g.is(".") || g.is("[") || g.is("]")
                        || g.is("extends") || g.is("super") || g.is("&")
                        || (g.isKeyword() && JavaLexer.PRIMITIVE_TYPES.contains(g.text())))) {
                    return -1; // not a generic type, e.g. "a < b"
                }
                if (depth == 0) {
                    j++;
                    break;
                }
            }
        }
        // arrays: int[] / String[][]
        while (j + 1 < tokens.size() && tokens.get(j).is("[") && tokens.get(j + 1).is("]")) {
            j += 2;
        }
        // varargs: String... args
        if (j < tokens.size() && tokens.get(j).is("...")) j++;
        return j < tokens.size() ? j : -1;
    }

    private static boolean typeCanStartHere(List<Token> tokens, int i) {
        if (i == 0) return true;
        Token prev = tokens.get(i - 1);
        if (prev.isKeyword() && (JavaLexer.MODIFIERS.contains(prev.text()))) return true;
        if (prev.isIdentifier() && i >= 2 && tokens.get(i - 2).is("@")) return true; // @NonNull String x
        return prev.type() == Token.Type.SYMBOL && BEFORE_TYPE.contains(prev.text());
    }
}