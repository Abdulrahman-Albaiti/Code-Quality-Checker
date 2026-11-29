package com.ccq.core;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

public final class FileScanner {

    private FileScanner() {
    }

    public static List<Path> scan(Path input) throws IOException {
        if (!Files.exists(input)) {
            throw new IllegalArgumentException("Path not found: " + input);
        }

        if (Files.isRegularFile(input)) {
            if (!isJavaFile(input)) {
                throw new IllegalArgumentException("Not a .java file: " + input);
            }
            return List.of(input);
        }

        try (Stream<Path> paths = Files.walk(input)) {
            return paths
                    .filter(Files::isRegularFile)
                    .filter(FileScanner::isJavaFile)
                    .sorted()
                    .toList();
        }
    }

    private static boolean isJavaFile(Path path) {
        return path.getFileName().toString().endsWith(".java");
    }
}
