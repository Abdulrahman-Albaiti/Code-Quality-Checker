package com.ccq.rules.variables;

import com.ccq.core.Category;
import com.ccq.core.Config;
import com.ccq.core.Defect;
import com.ccq.core.Rule;
import com.ccq.core.RuleIds;
import com.ccq.core.SourceFile;

import java.util.List;

/** VAR-NEVER-USED: the variable is declared but never mentioned again. */
public class NeverUsedVariableRule implements Rule {

    @Override
    public String getId() {
        return RuleIds.NEVER_USED_VARIABLE;
    }

    @Override
    public Category getCategory() {
        return Category.VARIABLE;
    }

    @Override
    public void check(SourceFile file, Config config, List<Defect> defects) {
        if (file == null || defects == null || !file.isParsed()) return;

        file.getAst().ifPresent(ast -> {
            for (VariableUsage.Info info : VariableUsage.scan(ast)) {
                if (info.reads() == 0 && info.writes() == 0) {
                    String name = info.declarator().getNameAsString();
                    defects.add(defect(file, config,
                            VarUtils.line(info.declarator()), VarUtils.column(info.declarator()),
                            "Variable '" + name + "' is declared but never used.",
                            "Remove the declaration of '" + name + "'."));
                }
            }
        });
    }
}