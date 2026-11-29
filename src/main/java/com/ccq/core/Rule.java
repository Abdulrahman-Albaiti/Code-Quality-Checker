package com.ccq.core;

import java.util.List;



public interface Rule {

    String getId();

    Category getCategory();

    void check(SourceFile file, Config config, List<Defect> defects);


    default boolean requiresAst() {
        return getCategory() != Category.SYNTAX;
    }


    default Defect defect(SourceFile file, Config config, int line, int column,
                          String message, String suggestion) {
        return new Defect(getId(), getCategory(), config.getSeverity(getId()),
                file.getDisplayName(), line, column, message, suggestion);
    }
}
