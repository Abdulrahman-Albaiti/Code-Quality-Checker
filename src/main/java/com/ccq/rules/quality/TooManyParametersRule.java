package com.ccq.rules.quality;

import com.ccq.core.Category;
import com.ccq.core.Config;
import com.ccq.core.Defect;
import com.ccq.core.Rule;
import com.ccq.core.RuleIds;
import com.ccq.core.SourceFile;
import com.github.javaparser.ast.body.MethodDeclaration;

import java.util.List;

/** Reports methods that declare more than {@code quality.maxParameters} parameters. */
public class TooManyParametersRule implements Rule {

    private static final int DEFAULT_MAX_PARAMETERS = 4;

    @Override
    public String getId() {
        return RuleIds.TOO_MANY_PARAMETERS;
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
        int maxParameters = config.getInt("quality.maxParameters", DEFAULT_MAX_PARAMETERS);

        file.getAst().ifPresent(ast -> {
            for (MethodDeclaration method : ast.findAll(MethodDeclaration.class)) {
                int count = method.getParameters().size();
                if (count > maxParameters) {
                    int line = method.getName().getBegin().map(p -> p.line).orElse(1);
                    int column = method.getName().getBegin().map(p -> p.column).orElse(1);
                    defects.add(defect(file, config, line, column,
                            "Method '" + method.getNameAsString() + "' has " + count
                                    + " parameters (limit: " + maxParameters + ").",
                            "Group related parameters into a parameter object (for example a small "
                                    + "class or record) or split the method."));
                }
            }
        });
    }
}