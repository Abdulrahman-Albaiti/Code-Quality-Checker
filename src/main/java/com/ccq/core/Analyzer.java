package com.ccq.core;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;


public class Analyzer {

    private final Config config;
    private final SourceLoader loader;
    private final List<Rule> rules = new ArrayList<>();

    public Analyzer(Config config, SourceLoader loader) {
        this.config = config;
        this.loader = loader;
    }

    public void register(Rule rule) {
        rules.add(rule);
    }

    public List<Rule> getRules() {
        return Collections.unmodifiableList(rules);
    }

    public AnalysisResult analyze(List<Path> files) {
        List<String> analyzedFiles = new ArrayList<>();
        List<Defect> defects = new ArrayList<>();
        List<String> notes = new ArrayList<>();

        for (Path path : files) {
            SourceFile file;
            try {
                file = loader.load(path);
            } catch (IOException e) {
                notes.add(path + ": could not be read (" + e.getMessage() + ")");
                continue;
            }
            analyzedFiles.add(file.getDisplayName());

            if (!file.isParsed()) {
                String firstProblem = file.getParseProblems().isEmpty()
                        ? "" : " Parser says: " + file.getParseProblems().get(0);
                notes.add(file.getDisplayName()
                        + ": has syntax errors, so only syntax checks were run." + firstProblem);
            }

            for (Rule rule : rules) {
                if (rule.requiresAst() && !file.isParsed()) {
                    continue;
                }
                try {
                    rule.check(file, config, defects);
                } catch (Exception e) {
                    System.err.printf("Rule %s failed on %s: %s%n",
                            rule.getId(), file.getDisplayName(), e);
                }
            }
        }

        return new AnalysisResult(analyzedFiles, defects, notes);
    }
}
