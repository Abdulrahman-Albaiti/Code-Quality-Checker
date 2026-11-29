package com.ccq.core;

import com.github.javaparser.ast.CompilationUnit;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

/**
 * Everything a rule needs to know about one analyzed file.
 -Syntax rules (Member 2) use {@link #getContent()} / {@link #getLines()}.
 -AST rules (Members 3, 4, 5) use {@link #getAst()}.
 -The AST is empty when the file has syntax errors and could not be parsed.
 */
public class SourceFile {

    private final Path path;
    private final String displayName;
    private final String content;
    private final List<String> lines;
    private final CompilationUnit ast;          // null if parsing failed
    private final List<String> parseProblems;   // why parsing failed (empty if it succeeded)

    public SourceFile(Path path, String displayName, String content,
                      CompilationUnit ast, List<String> parseProblems) {
        this.path = path;
        this.displayName = displayName;
        this.content = content;
        this.lines = List.of(content.split("\\R", -1));
        this.ast = ast;
        this.parseProblems = List.copyOf(parseProblems);
    }


    public Path getPath() {
        return path;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getContent() {
        return content;
    }

    public List<String> getLines() {
        return lines;
    }

    public Optional<CompilationUnit> getAst() {
        return Optional.ofNullable(ast);
    }

    public boolean isParsed() {
        return ast != null;
    }

    public List<String> getParseProblems() {
        return parseProblems;
    }
}
