# projectmem - viewel

_Last updated: 2026-12-11_

## Project purpose
Viewel compiles reusable text-and-button views and presents them as native Paper dialogs. The platform-neutral API owns declarations, state and templates. The Paper module owns presentation, callbacks, session navigation and cleanup.

## Recent issues
- [OPEN] #0016 IntelliJ file analysis skips the seven independent verification sources outside the imported root project [verification] (open)
  - Partial attempt: Root IDE lint excludes both independent Gradle projects. UI interaction was stopped. Gradle consumer runs with metadata and POM-only and MCTest Gradle check passed.
- [OPEN] #0004 Isolated Windows client exited in nvoglv64.dll after successful 26.4 E2E and resource-pack reload checks [verification/mctest] (open)
  - Partial attempt: Relaunched the isolated client. Korean seven-route E2E and real failed-download recovery passed. Underlying native driver crash remains undiagnosed.
- [DONE] #0022 The held-item provider example can return an empty main-hand stack, which PaperDialogRenderers rejects as an empty item body. [docs/schema.md] (fixed)
- [DONE] #0021 IntelliJ flagged qualified Adventure keys and intentional integer division while inspecting the new font metrics code. [resource-pack/src/main/java/io/github/toxicity188/viewel/pack/FontReader.java] (fixed)
- [DONE] #0020 Font metrics introduced in 39350ac2 lack complete public Javadoc, JetBrains contracts, and consistent source formatting. [resource-pack/src/main/java/io/github/toxicity188/viewel/pack/FontMetrics.java] (fixed)
- [DONE] #0019 Canvas notice added an OK footer and dismissed the current dialog before navigation. Keeping the dialog exposed a logical-only Close button. [paper/src/main/java/io/github/toxicity188/viewel/paper/PaperDialogRenderers.java] (fixed)
- [DONE] #0018 Public Java declarations lack version and contract Javadoc, and ViewAction.java is missing its final newline [api/src/main/java/io/github/toxicity188/viewel] (fixed)
- [DONE] #0017 IntelliJ batch lint reports nullable YAML decode paths, renderer contracts and redundant code across Viewel modules [api, paper, resource-pack, test-plugin, settings.gradle.kts] (fixed)
- [DONE] #0015 The default /vieweltest opened a native profile on a fresh connection even with the latest journal ZIP. The server log showed pack compilation and command execution without a pack offer or client load acknowledgement. [test-plugin/src/main/java/io/github/toxicity188/viewel/demo/ViewelTest.java] (fixed)
- [DONE] #0014 Paper build uses Gradle's deprecated configuration creation delegate, which is scheduled for removal in Gradle 10. [paper/build.gradle.kts:6] (fixed)
- [DONE] #0013 The first full 176x166 journal anvil background occluded the native text while item stacks remained visible on Minecraft 26.4. (fixed)
- [DONE] #0012 Framebuffer close-ups showed bottom-aligned button captions and top-aligned stat values. First Korean caption atlas changed the width of buttons and missed the left-edge click. (fixed)
- ...and 10 older fixed issues not shown (`pjm search`, or `get_issue(issue_id)` via MCP)

## Decisions
- Stage 1 compiles typed declarations through the engine registry and routes Native, Canvas, and extension callbacks through the existing owner-thread session. [paper/src/main/java/io/github/toxicity188/viewel/paper/PaperViewel.java]
- An explicit anvil renderer uses the embedded upstream wrapper and a FoliaLib player executor. Paper 26.4 and Folia 26.3 support was observed. Invalid anvil forms or adapter failures are errors. Entity timers and standalone resource pack target contracts are unchanged. [paper/src/main/java/io/github/toxicity188/viewel/paper/PaperAnvil.java]
- Refactor: refactor: code style [api/src/main/java/io/github/toxicity188/viewel/animation/AnimationPlayback.java]
- Refactor: refactor: code formatting [api/src/main/java/io/github/toxicity188/viewel/Viewel.java]

## Notes
- gotcha: gaml 1.0.0 requires @YamlNullable on optional record components and rejects serializing the active adapter value under a second type as a cycle. [api/src/main/java/io/github/toxicity188/viewel/ViewelGaml.java]
- Merge: Merge pull request #4 from toxicity188/integration/canvas-raster-animation
- New feature: feat: focus border [resource-pack/src/main/java/io/github/toxicity188/viewel/pack/FocusBorder.java]
- New feature: feat: font metrics [paper/src/main/java/io/github/toxicity188/viewel/paper/PaperCanvas.java]
- New feature: feat: font metrics [paper/src/main/java/io/github/toxicity188/viewel/paper/PaperCanvas.java]
- New feature: feat: focus border [resource-pack/src/main/java/io/github/toxicity188/viewel/pack/FocusBorder.java]

## Key files
- `26.4`
- `nvoglv64.dll`
- `compare-design.mjs`
- `20.59`
- `18.15`
- `9.9.3`
- `1.0.0`
- `docs/design-comparison/anvil-26.4-en.jpg`
- `26.3`
- `configurations.create`
- `paper/src/main/java/io/github/toxicity188/viewel/paper/PaperCanvas.java`
- `README.md`
- `docs/canvas.md`
- `docs/client-testing.md`
- `docs/design-comparison/README.md`
- `docs/design-comparison/playback/animation-idle-0-en.jpg`
- `docs/design-comparison/playback/animation-idle-1-en.jpg`
- `docs/design-comparison/playback/animation-idle-2-en.jpg`
- `docs/design-comparison/playback/animation-idle-3-en.jpg`
- `docs/design-comparison/playback/animation-paused-0-en.jpg`

## Open questions
- None logged yet.
