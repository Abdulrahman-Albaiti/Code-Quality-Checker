package com.ccq.core;


public enum Category {
    SYNTAX("Syntax and Compilation Defects"),
    VARIABLE("Variable and Data Handling Defects"),
    LOGIC("Logic and Programming Defects"),
    QUALITY("Code Quality and Maintainability Defects");

    private final String displayName;

    Category(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
