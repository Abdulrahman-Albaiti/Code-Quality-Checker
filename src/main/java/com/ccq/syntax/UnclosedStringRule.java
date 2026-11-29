package com.ccq.syntax;

import com.ccq.core.Category;
import com.ccq.core.Config;
import com.ccq.core.Defect;
import com.ccq.core.Rule;
import com.ccq.core.RuleIds;
import com.ccq.core.SourceFile;

import java.util.List;

/** Rule 5: a string "..." or char '...' (or text block """) that is never closed. */
public class UnclosedStringRule implements Rule {

    @Override
    public String getId() {
        return RuleIds.UNCLOSED_STRING;
    }

    @Override
    public Category getCategory() {
        return Category.SYNTAX;
    }

    @Override
    public void check(SourceFile file, Config config, List<Defect> defects) {
        for (JavaLexer.Problem p : JavaLexer.tokenize(file.getContent()).problems()) {
            switch (p.type()) {
                case UNCLOSED_STRING -> defects.add(defect(file, config, p.line(), p.column(),
                        "String literal is not closed before the end of the line.",
                        "Add the closing double quote (\")."));
                case UNCLOSED_CHAR -> defects.add(defect(file, config, p.line(), p.column(),
                        "Character literal is not closed.",
                        "Add the closing single quote ('). A char holds exactly one character, e.g. 'a'."));
                case UNCLOSED_TEXT_BLOCK -> defects.add(defect(file, config, p.line(), p.column(),
                        "Text block \"\"\" is never closed.",
                        "Add the closing \"\"\" at the end of the text block."));
                default -> { }
            }
        }
    }
}