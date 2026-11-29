package com.ccq.core;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ParseResult;
import com.github.javaparser.ParserConfiguration;
import com.github.javaparser.Problem;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.symbolsolver.JavaSymbolSolver;
import com.github.javaparser.symbolsolver.resolution.typesolvers.CombinedTypeSolver;
import com.github.javaparser.symbolsolver.resolution.typesolvers.JavaParserTypeSolver;
import com.github.javaparser.symbolsolver.resolution.typesolvers.ReflectionTypeSolver;

import java.io.IOException;
import java.nio.charset.MalformedInputException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;


public class SourceLoader {

    private final JavaParser parser;


    public SourceLoader(Path sourceRoot) {
        CombinedTypeSolver typeSolver = new CombinedTypeSolver();
        typeSolver.add(new ReflectionTypeSolver());
        if (sourceRoot != null && Files.isDirectory(sourceRoot)) {
            typeSolver.add(new JavaParserTypeSolver(sourceRoot));
        }

        ParserConfiguration configuration = new ParserConfiguration()
                .setLanguageLevel(ParserConfiguration.LanguageLevel.JAVA_17)
                .setSymbolResolver(new JavaSymbolSolver(typeSolver));

        this.parser = new JavaParser(configuration);
    }

    public SourceFile load(Path path) throws IOException {
        String content = readFile(path);

        ParseResult<CompilationUnit> result = parser.parse(content);
        CompilationUnit ast = null;
        List<String> problems = new ArrayList<>();

        if (result.isSuccessful() && result.getResult().isPresent()) {
            ast = result.getResult().get();
        } else {
            for (Problem problem : result.getProblems()) {
                problems.add(describe(problem));
            }
        }

        return new SourceFile(path, displayName(path), content, ast, problems);
    }


    private static String readFile(Path path) throws IOException {
        try {
            return Files.readString(path, StandardCharsets.UTF_8);
        } catch (MalformedInputException e) {
            return Files.readString(path, StandardCharsets.ISO_8859_1);
        }
    }


    private static String displayName(Path path) {
        Path absolute = path.toAbsolutePath().normalize();
        Path workingDir = Path.of("").toAbsolutePath();
        Path shown = absolute.startsWith(workingDir) ? workingDir.relativize(absolute) : absolute;
        return shown.toString().replace('\\', '/');
    }

    private static String describe(Problem problem) {
        String location = problem.getLocation()
                .flatMap(tokenRange -> tokenRange.getBegin().getRange())
                .map(range -> "line " + range.begin.line + ": ")
                .orElse("");
        String message = problem.getMessage().lines().findFirst().orElse("");
        return location + message;
    }
}
