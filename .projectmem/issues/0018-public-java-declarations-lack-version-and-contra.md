# #0018 Public Java declarations lack version and contract Javadoc, and ViewAction.java is missing its final newline

- 2026-12-11T04:41:53Z `issue`: Public Java declarations lack version and contract Javadoc, and ViewAction.java is missing its final newline [api/src/main/java/io/github/toxicity188/viewel]
- 2026-12-11T04:59:20Z `attempt`: Audited Java declarations with javac AST and DocTrees, normalized source whitespace and Gradle sections, and aligned JetBrains contracts with implementations. Build, tests, Javadocs, and both consumer modes passed. (worked)
- 2026-12-11T05:00:30Z `fix`: Audited 104 Java and Gradle sources. Fixed formatting, completed @since coverage for public declarations and 15 packages, and aligned JetBrains nullability. All 43 tests, Javadocs, both consumer modes, and MCTest build check passed.
