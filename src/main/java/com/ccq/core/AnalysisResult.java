package com.ccq.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;


public class AnalysisResult {

    private final List<String> analyzedFiles;
    private final List<Defect> defects;
    private final List<String> notes;
    private final Map<Severity, Integer> bySeverity = new EnumMap<>(Severity.class);
    private final Map<Category, Integer> byCategory = new EnumMap<>(Category.class);

    public AnalysisResult(List<String> analyzedFiles, List<Defect> defects, List<String> notes) {
        this.analyzedFiles = List.copyOf(analyzedFiles);
        List<Defect> sorted = new ArrayList<>(defects);
        Collections.sort(sorted);
        this.defects = Collections.unmodifiableList(sorted);
        this.notes = List.copyOf(notes);

        for (Severity s : Severity.values()) bySeverity.put(s, 0);
        for (Category c : Category.values()) byCategory.put(c, 0);
        for (Defect d : this.defects) {
            bySeverity.merge(d.severity(), 1, Integer::sum);
            byCategory.merge(d.category(), 1, Integer::sum);
        }
    }

    public List<String> getAnalyzedFiles() {
        return analyzedFiles;
    }

    public int getFileCount() {
        return analyzedFiles.size();
    }

    public List<Defect> getDefects() {
        return defects;
    }

    public int getTotalDefects() {
        return defects.size();
    }

    public int count(Severity severity) {
        return bySeverity.get(severity);
    }

    public int count(Category category) {
        return byCategory.get(category);
    }


    public List<String> getNotes() {
        return notes;
    }


    public Map<String, List<Defect>> getDefectsByFile() {
        Map<String, List<Defect>> grouped = new LinkedHashMap<>();
        for (String file : analyzedFiles) {
            grouped.put(file, new ArrayList<>());
        }
        for (Defect d : defects) {
            grouped.computeIfAbsent(d.fileName(), k -> new ArrayList<>()).add(d);
        }
        return grouped;
    }
}
