package com.ccq.core;

/*
How serious a defect is. Ordered from most to least serious.
 */
public enum Severity {
    CRITICAL("Code will not compile or will certainly fail at runtime"),
    HIGH("Very likely to cause a bug or wrong behavior"),
    MEDIUM("Possible bug or bad practice that should be fixed"),
    LOW("Style or maintainability issue");

    private final String description;

    Severity(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}
