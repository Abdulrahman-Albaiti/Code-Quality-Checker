package com.ccq.core;


public record Defect(
        String ruleId,
        Category category,
        Severity severity,
        String fileName,
        int line,
        int column,
        String message,
        String suggestion) implements Comparable<Defect> {

    @Override
    public int compareTo(Defect other) {
        int result = this.fileName.compareTo(other.fileName);
        if (result != 0) return result;
        result = this.severity.compareTo(other.severity);
        if (result != 0) return result;
        result = Integer.compare(this.line, other.line);
        if (result != 0) return result;
        return Integer.compare(this.column, other.column);
    }
}
