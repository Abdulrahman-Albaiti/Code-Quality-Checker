package com.ccq.syntax;

import com.ccq.core.Category;
import com.ccq.core.Config;
import com.ccq.core.Defect;
import com.ccq.core.Rule;
import com.ccq.core.RuleIds;
import com.ccq.core.SourceFile;

import java.util.List;

/** Rule 6: a block comment that is opened and never closed. */
public class UnclosedCommentRule implements Rule {

    @Override
    public String getId() {
        return RuleIds.UNCLOSED_COMMENT;
    }

    @Override
    public Category getCategory() {
        return Category.SYNTAX;
    }

    @Override
    public void check(SourceFile file, Config config, List<Defect> defects) {
        for (JavaLexer.Problem p : JavaLexer.tokenize(file.getContent()).problems()) {
            if (p.type() == JavaLexer.ProblemType.UNCLOSED_COMMENT) {
                defects.add(defect(file, config, p.line(), p.column(),
                        "Block comment is never closed, so the rest of the file is treated as a comment.",
                        "Close the comment with */."));
            }
        }
    }
}