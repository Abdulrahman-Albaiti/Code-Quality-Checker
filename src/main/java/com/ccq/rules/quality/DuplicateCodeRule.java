package com.ccq.rules.quality;

import com.ccq.core.*;
import com.github.javaparser.ast.comments.Comment;
import com.github.javaparser.ast.stmt.BlockStmt;
import com.github.javaparser.ast.stmt.Statement;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class DuplicateCodeRule implements Rule {

    @Override
    public String getId() {
        return RuleIds.DUPLICATE_CODE;
    }

    @Override
    public Category getCategory() {
        return Category.QUALITY;
    }

    @Override
    public void check(SourceFile file, Config config, List<Defect> defects) {
        if (file == null || !file.isParsed()) {
            return;
        }
        int min = config.getInt("quality.duplicateMinStatements", 5);


        Map<String, Integer> seenBlocks = new HashMap<>();

        file.getAst().ifPresent(ast -> {
            for (BlockStmt block : ast.findAll(BlockStmt.class)) {
                List<Statement> stmts = block.getStatements();


                for (int i = 0; i <= stmts.size() - min; i++) {
                    String chunk = buildNormalizedChunk(stmts, i, min);
                    int currentLine = stmts.get(i).getBegin().map(p -> p.line).orElse(1);

                    if (seenBlocks.containsKey(chunk)) {
                        int originalLine = seenBlocks.get(chunk);
                        defects.add(defect(file, config, currentLine, 1,
                                "Duplicate code found (original occurrence at line " + originalLine + ").",
                                "Extract the repeated statements into a separate method."));
                        i += min - 1;
                    } else {
                        seenBlocks.put(chunk, currentLine);
                    }
                }
            }
        });
    }


    private String buildNormalizedChunk(List<Statement> stmts, int start, int count) {
        StringBuilder sb = new StringBuilder();
        for (int i = start; i < start + count; i++) {
            Statement copy = stmts.get(i).clone();
            copy.removeComment();
            copy.getAllContainedComments().forEach(Comment::remove);
            sb.append(copy.toString()).append("\n");
        }
        return sb.toString();
    }
}