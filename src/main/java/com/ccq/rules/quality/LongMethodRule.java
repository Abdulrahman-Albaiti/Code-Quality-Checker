package com.ccq.rules.quality;

import com.ccq.core.Category;
import com.ccq.core.Config;
import com.ccq.core.Defect;
import com.ccq.core.Rule;
import com.ccq.core.RuleIds;
import com.ccq.core.SourceFile;
import com.github.javaparser.Range;
import com.github.javaparser.ast.body.MethodDeclaration;

import java.util.List;

public class LongMethodRule implements Rule {

    private static final int DEFAULT_MAX_LINES = 30;

    @Override
    public String getId() {
        return RuleIds.LONG_METHOD;
    }

    @Override
    public Category getCategory() {
        return Category.QUALITY;
    }

    @Override
    public void check(SourceFile file, Config config, List<Defect> defects) {
        if (file == null || config == null || defects == null || !file.isParsed()) {
            return;
        }
        int maxLines = config.getInt("quality.maxMethodLines", DEFAULT_MAX_LINES);

        file.getAst().ifPresent(ast -> {
            for (MethodDeclaration method : ast.findAll(MethodDeclaration.class)) {
                if (method.getRange().isEmpty()) {
                    continue; // no source position available
                }
                Range range = method.getRange().get();
                int lines = range.end.line - range.begin.line + 1;
                if (lines > maxLines) {
                    int line = method.getName().getBegin().map(p -> p.line).orElse(range.begin.line);
                    int column = method.getName().getBegin().map(p -> p.column).orElse(range.begin.column);
                    defects.add(defect(file, config, line, column,
                            "Method '" + method.getNameAsString() + "' is " + lines
                                    + " lines long (limit: " + maxLines + ").",
                            "Split the method into smaller methods that each do one thing."));
                }
            }
        });
    }
}