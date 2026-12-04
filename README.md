# Code Quality Checker

A command-line tool that analyzes Java source files and produces an organized **PDF report** of
the defects it finds: syntax errors, variable problems, logic bugs, and code-quality issues.
Each defect has a severity, a location (line and column), an explanation, and a suggested fix.

---

## Features

- Scans a single `.java` file or a whole folder (recursively).
- **27 rules** in 4 categories: Syntax, Variables, Logic, and Quality.
- **4 severity levels**: `CRITICAL`, `HIGH`, `MEDIUM`, `LOW`.
- Syntax checks still run on files that do not compile, using the project's own lexer.
  The other checks need the parsed syntax tree, so they are skipped for those files.
- You can change severities and limits in `ccq.properties` without rebuilding.
- The PDF report has colored severity labels, summary tables, a per-file overview, and a
  detailed table of defects for each file.

---

## Requirements

| Tool  | Version |
|-------|---------|
| JDK   | 17 or newer |
| Maven | 3.x (or the Maven bundled with IntelliJ IDEA) |

Libraries are downloaded automatically by Maven:
- [JavaParser](https://javaparser.org/) (with its symbol solver): parses Java code and resolves types
- [OpenPDF](https://github.com/LibrePDF/OpenPDF): generates the PDF report
- JUnit 5: tests

---

## Build

```bash
mvn clean package
```

This compiles the code, runs the tests, and creates one runnable jar that includes all libraries:

```
target/Code-Quality-Checker-1.0-SNAPSHOT.jar
```

> In IntelliJ IDEA, open the **Maven** tool window and run `Lifecycle → package`.

---

## Usage

```bash
java -jar target/Code-Quality-Checker-1.0-SNAPSHOT.jar <file-or-folder>
```

Examples:

```bash
# Analyze all sample files
java -jar target/Code-Quality-Checker-1.0-SNAPSHOT.jar samples

# Analyze a single file
java -jar target/Code-Quality-Checker-1.0-SNAPSHOT.jar samples/mixed/MixedErrors.java
```

Console output:

```
Analyzed 21 file(s): 89 defect(s) found (CRITICAL 19, HIGH 6, MEDIUM 13, LOW 51)
PDF report saved to output\report.pdf
```

The report is written to **`output/report.pdf`**, in the folder you run the command from.

| Exit code | Meaning |
|-----------|---------|
| `0` | Analysis finished |
| `1` | Wrong arguments, path not found, or not a `.java` file |
| `2` | Unexpected error |

---

## The PDF Report

| Section | Content |
|---------|---------|
| **Header** | Date, input path, number of files analyzed, total defects |
| **1. Summary** | Colored count for each severity, a table of what each severity means, and defects by category |
| **2. Defects per File** | One row per file with counts by severity and a total |
| **3. Notes** | Files that have syntax errors and were therefore only syntax-checked (shown only when there are any) |
| **4. Detailed Findings** | One section per file: a table with **Severity · Line · Rule · Problem · Suggestion** |

Defects are sorted by file, then severity (most serious first), then line.
Table header rows repeat on each new page, and every page has a page number.

---

## Rules

### Syntax and Compilation (`SYN-*`)
| Rule ID | Detects | Default severity |
|---------|---------|------------------|
| `SYN-MISSING-SEMICOLON` | Statement without a `;` | CRITICAL |
| `SYN-UNMATCHED-BRACE` | `{` / `}` that do not match | CRITICAL |
| `SYN-UNCLOSED-PAREN` | `(` that is never closed, or extra `)` | CRITICAL |
| `SYN-UNCLOSED-BRACKET` | `[` that is never closed, or extra `]` | CRITICAL |
| `SYN-UNCLOSED-STRING` | String or char literal that is not closed | CRITICAL |
| `SYN-UNCLOSED-COMMENT` | `/*` comment that is never closed | CRITICAL |
| `SYN-INVALID-VARIABLE-DECL` | Malformed variable declaration | CRITICAL |
| `SYN-INVALID-METHOD-DECL` | Malformed method declaration | CRITICAL |

### Variable and Data Handling (`VAR-*`)
| Rule ID | Detects | Default severity |
|---------|---------|------------------|
| `VAR-UNUSED` | Variable is assigned, but its value is never read | MEDIUM |
| `VAR-NEVER-USED` | Variable is declared and never used | LOW |
| `VAR-UNDEFINED` | Variable is used but never declared | CRITICAL |
| `VAR-UNINITIALIZED` | Variable is read before it gets a value | HIGH |
| `VAR-INCORRECT-TYPE` | Value of the wrong type is assigned | CRITICAL |
| `VAR-UNSAFE-CONVERSION` | Narrowing cast that can lose data (e.g. `(int) price`) | MEDIUM |

### Logic and Programming (`LOG-*`)
| Rule ID | Detects | Default severity |
|---------|---------|------------------|
| `LOG-INCORRECT-CONDITION` | Suspicious conditions, e.g. comparing strings with `==` | HIGH |
| `LOG-DEAD-CODE` | Unreachable code after `return`, `throw`, `break`, or `continue` | MEDIUM |
| `LOG-EMPTY-BRANCH` | Empty `if` / `else` block | LOW |
| `LOG-INFINITE-LOOP` | Loop that never ends (e.g. `while (true)` with no `break`) | HIGH |
| `LOG-MISSING-RETURN` | A path through the method does not return a value | CRITICAL |
| `LOG-INCORRECT-LOOP` | Loop counter moves away from its end condition | HIGH |
| `LOG-DIVISION-BY-ZERO` | Division or modulo by zero | HIGH |

### Code Quality and Maintainability (`QUA-*`)
| Rule ID | Detects | Default severity |
|---------|---------|------------------|
| `QUA-DUPLICATE-CODE` | Repeated blocks of statements | MEDIUM |
| `QUA-MISSING-COMMENTS` | Class or method without a Javadoc comment | LOW |
| `QUA-POOR-NAMING` | Names that are too short or break Java naming conventions | LOW |
| `QUA-DEEP-NESTING` | Blocks nested too deeply | MEDIUM |
| `QUA-LONG-METHOD` | Methods with too many lines | MEDIUM |
| `QUA-TOO-MANY-PARAMETERS` | Methods with too many parameters | MEDIUM |

---

## Configuration

Default settings live in `src/main/resources/ccq.properties` and are packed into the jar.
To override them, put a file named **`ccq.properties`** in the folder you run the tool from.
You only need to include the keys you want to change.

```properties
# Limits for the quality rules
quality.maxMethodLines=30
quality.maxParameters=4
quality.maxNestingDepth=3
quality.duplicateMinStatements=5
quality.allowedShortNames=i,j,k,e

# Severity of any rule: CRITICAL, HIGH, MEDIUM or LOW
severity.QUA-MISSING-COMMENTS=LOW
severity.LOG-DIVISION-BY-ZERO=HIGH
```

If a severity is missing or invalid, the rule uses `MEDIUM`.

---

## Project Structure

```
Code-Quality-Checker/
├── pom.xml
├── samples/                     Example files with known defects
│   ├── syntax/  variables/  quality/  mixed/
├── src/main/java/com/ccq/
│   ├── Main.java                Entry point; registers all rules
│   ├── core/                    Shared framework
│   │   ├── Analyzer.java        Runs every rule on every file
│   │   ├── AnalysisResult.java  Sorted defects and counts
│   │   ├── Config.java          Reads ccq.properties
│   │   ├── Defect.java          One finding (rule, severity, location, message, suggestion)
│   │   ├── FileScanner.java     Finds .java files
│   │   ├── Rule.java            Interface every rule implements
│   │   ├── RuleIds.java         All rule ID constants
│   │   ├── Severity.java, Category.java
│   │   └── SourceFile.java, SourceLoader.java   Reads and parses files
│   ├── syntax/                  Syntax rules + JavaLexer and BracketMatcher
│   ├── rules/variables/         Variable rules
│   ├── rules/logic/             Logic rules
│   ├── rules/quality/           Quality rules
│   └── report/PdfReport.java    Builds the PDF report
├── src/main/resources/ccq.properties
└── src/test/java/               JUnit tests
```

### How it works

```
Main ──► Config.load()
     ──► FileScanner.scan(path)          finds all .java files
     ──► Analyzer.analyze(files)
            for each file: SourceLoader parses it with JavaParser
            for each rule: rule.check(file, config, defects)
               (rules that need the syntax tree are skipped for files with syntax errors)
     ──► AnalysisResult                  sorted defects and counts
     ──► PdfReport.write()               output/report.pdf
```

---

## Adding a New Rule

1. Add an ID constant to `core/RuleIds.java`.
2. Create a class that implements `core/Rule`:

   ```java
   public class MyRule implements Rule {
       public String getId()          { return RuleIds.MY_RULE; }
       public Category getCategory()  { return Category.LOGIC; }

       public void check(SourceFile file, Config config, List<Defect> defects) {
           file.getAst().ifPresent(ast -> {
               // find problems in the AST, then:
               // defects.add(defect(file, config, line, column, "Problem...", "Suggestion..."));
           });
       }
   }
   ```

   `requiresAst()` returns `true` by default for every category except `SYNTAX`.
3. Register the rule in `Main.registerRules(...)`, or in your category's `*Rules.rules()` list.
4. Add its severity to `ccq.properties` (`severity.MY-RULE=HIGH`).
5. Add a sample file under `samples/` and a test under `src/test/java/`.

---

## Testing

```bash
mvn test
```

The tests cover all four rule categories and the PDF report.

---

## Team

| Member | Responsibility |
|--------|----------------|
| Member 1 | Core framework, configuration, report |
| Member 2 | Syntax rules (`com.ccq.syntax`) |
| Member 3 | Variable rules (`com.ccq.rules.variables`) |
| Member 4 | Logic rules (`com.ccq.rules.logic`) |
| Member 5 | Quality rules (`com.ccq.rules.quality`) |
