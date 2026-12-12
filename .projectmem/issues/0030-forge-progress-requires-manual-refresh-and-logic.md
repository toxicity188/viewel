# #0030 Forge progress requires manual refresh and logical sessions lack a one-shot fallback on termination or retirement.

- 2026-12-12T04:40:02Z `issue`: Forge progress requires manual refresh and logical sessions lack a one-shot fallback on termination or retirement. [paper/src/main/java/io/github/toxicity188/viewel/paper/PaperViewel.java]
- 2026-12-12T04:44:56Z `attempt`: Added refresh safety and cancellable close callbacks, switched the demo to automatic forge updates. Gradle test and shadowJar passed. New lifecycle and client scenarios pending. (partial)
- 2026-12-12T04:46:45Z `attempt`: New SessionTerminationTest passed 11 of 12 cases. TIMEOUT failed the revision assertion after a state change. (partial)
- 2026-12-12T04:50:20Z `attempt`: Separated the ordinary dirty send from timeout retirement in the test. All Gradle tests, check, build and Javadoc passed. English 26.4 Canvas and Native progressed to 100%, with only interrupted attempts logged. (worked)
- 2026-12-12T04:57:27Z `fix`: 67 Gradle tests passed, including SessionTerminationTest for terminal sends, cancellation, screen loss, retirement, stale revisions and shutdown. Paper 26.4 build 64 English and Korean Canvas and Native sent final forge results without input. The server logged exactly one fallback per intercepted EXPLICIT, REPLACE and QUIT attempt.
