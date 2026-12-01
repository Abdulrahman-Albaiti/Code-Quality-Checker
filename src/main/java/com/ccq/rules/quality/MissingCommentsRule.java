package com.ccq.rules.quality;

import com.ccq.core.Category;
import com.ccq.core.Config;
import com.ccq.core.Defect;
import com.ccq.core.Rule;
import com.ccq.core.RuleIds;
import com.ccq.core.SourceFile;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;

import java.util.List;

public class MissingCommentsRule implements Rule {

    @Override
    public String getId() {
        return RuleIds.MISSING_COMMENTS;
    }

    @Override
    public Category getCategory() {
        return Category.QUALITY;
    }

    @Override
    public void check(SourceFile file, Config config, List<Defect> defects) {
        if (file == null || config == null || defects == null || !file.isParsed()) {
            return;
        }
        file.getAst().ifPresent(ast -> {
            for (ClassOrInterfaceDeclaration type : ast.findAll(ClassOrInterfaceDeclaration.class)) {
                if (type.isInterface() || !type.isPublic() || type.getJavadocComment().isPresent()) {
                    continue;
                }
                defects.add(defect(file, config,
                        type.getName().getBegin().map(p -> p.line).orElse(1),
                        type.getName().getBegin().map(p -> p.column).orElse(1),
                        "Public class '" + type.getNameAsString() + "' has no Javadoc comment.",
                        "Add a Javadoc comment describing the purpose of the class."));
            }
            for (MethodDeclaration method : ast.findAll(MethodDeclaration.class)) {
                if (!method.isPublic() || method.isAnnotationPresent("Override")
                        || method.getJavadocComment().isPresent()) {
                    continue;
                }
                defects.add(defect(file, config,
                        method.getName().getBegin().map(p -> p.line).orElse(1),
                        method.getName().getBegin().map(p -> p.column).orElse(1),
                        "Public method '" + method.getNameAsString() + "' has no Javadoc comment.",
                        "Add a Javadoc comment describing what the method does, its parameters "
                                + "(@param) and its return value (@return) where applicable."));
            }
        });
    }
}