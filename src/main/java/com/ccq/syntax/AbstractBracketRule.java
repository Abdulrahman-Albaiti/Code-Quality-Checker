package com.ccq.syntax;

import com.ccq.core.Category;
import com.ccq.core.Config;
import com.ccq.core.Defect;
import com.ccq.core.Rule;
import com.ccq.core.SourceFile;

import java.util.List;

/** Common code for the {}, () and [] rules. Each subclass picks its bracket kind. */
abstract class AbstractBracketRule implements Rule {

    private final BracketMatcher.Kind kind;
    private final String name;

    AbstractBracketRule(BracketMatcher.Kind kind, String name) {
        this.kind = kind;
        this.name = name;
    }

    @Override
    public Category getCategory() {
        return Category.SYNTAX;
    }

    @Override
    public void check(SourceFile file, Config config, List<Defect> defects) {
        List<Token> tokens = JavaLexer.tokenize(file.getContent()).tokens();

        for (BracketMatcher.Problem p : BracketMatcher.match(tokens)) {
            if (p.kind() != kind) continue;
            Token t = p.token();
            if (p.unclosed()) {
                defects.add(defect(file, config, t.line(), t.column(),
                        "Opening " + name + " '" + kind.open + "' is never closed.",
                        "Add the matching '" + kind.close + "' where this block/expression ends."));
            } else {
                defects.add(defect(file, config, t.line(), t.column(),
                        "Closing " + name + " '" + kind.close + "' has no matching '" + kind.open + "'.",
                        "Remove this '" + kind.close + "' or add the missing '" + kind.open + "' before it."));
            }
        }
    }
}