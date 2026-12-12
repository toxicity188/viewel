# #0031 Inspect PaperViewel for redundant conditions and non-atomic operations reported by IntelliJ IDEA.

- 2026-12-12T05:09:44Z `issue`: Inspect PaperViewel for redundant conditions and non-atomic operations reported by IntelliJ IDEA. [paper/src/main/java/io/github/toxicity188/viewel/paper/PaperViewel.java]
- 2026-12-12T05:12:44Z `attempt`: Reproduced retirement during guard (revision 3 instead of 2). AtomicLong CAS, explicit session return, stale request checks and binder coverage pass :paper:test. IDEA still warns on @Nullable var result. (partial)
- 2026-12-12T05:14:04Z `attempt`: Marked the external completion stage result as nullable. Exercised templateGaml and stale replacement together in SessionTerminationTest. IDEA reports no problems in all three changed Java files. Gradle test check :paper:build :paper:javadoc passed. (worked)
- 2026-12-12T05:14:06Z `fix`: PaperViewel atomically claims revisions after guards and only publishes unchanged generations. SessionTerminationTest passes retirement during guard, stale inline request and null result regressions. IDEA warnings fell from nine to zero. [paper/src/main/java/io/github/toxicity188/viewel/paper/PaperViewel.java]
