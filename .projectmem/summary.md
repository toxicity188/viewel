# projectmem - viewel

_Last updated: 2026-12-12_

## Project purpose
Viewel compiles reusable text-and-button views and presents them as native Paper dialogs. The platform-neutral API owns declarations, state and templates. The Paper module owns presentation, callbacks, session navigation and cleanup.

## Recent issues
- [OPEN] #0016 IntelliJ file analysis skips the seven independent verification sources outside the imported root project [verification] (open)
  - Partial attempt: Root IDE lint excludes both independent Gradle projects. UI interaction was stopped. Gradle consumer runs with metadata and POM-only and MCTest Gradle check passed.
- [OPEN] #0004 Isolated Windows client exited in nvoglv64.dll after successful 26.4 E2E and resource-pack reload checks [verification/mctest] (open)
  - Partial attempt: Relaunched the isolated client. Korean seven-route E2E and real failed-download recovery passed. Underlying native driver crash remains undiagnosed.
- [DONE] #0034 Raster MCTest checks an obsolete screen title after Canvas moved titles into the body. [verification/mctest/raster-scenario.py:65] (fixed)
- [DONE] #0033 Measure lossless raster run merging, RGB grouping and Adventure 5.2.0 compaction across Canvas output. [verification/mctest/RasterCosts.java] (fixed)
- [DONE] #0032 Running root-only :clean together with publication under Gradle parallelism failed to delete build while verification-repo was being populated. Verify with separate clean and publication as in CI. [build/verification-repo] (fixed)
- [DONE] #0031 Inspect PaperViewel for redundant conditions and non-atomic operations reported by IntelliJ IDEA. [paper/src/main/java/io/github/toxicity188/viewel/paper/PaperViewel.java] (fixed)
- [DONE] #0030 Forge progress requires manual refresh and logical sessions lack a one-shot fallback on termination or retirement. [paper/src/main/java/io/github/toxicity188/viewel/paper/PaperViewel.java] (fixed)
- [DONE] #0029 Assess whether a pack-only option can hide the global Dialog warning sprite while preserving discoverability, access to the warning screen and server exit. [resource-pack] (fixed)
- [DONE] #0028 The demo JournalPack starts its HTTP server before registering its listener. A registration failure leaks the server because the host never receives the pack. [test-plugin/src/main/java/io/github/toxicity188/viewel/demo/JournalPack.java:152] (fixed)
- [DONE] #0027 Viewel compilation and Paper startup use private Gaml instances and register listeners before the first bundle reload. Investigate shared binding and safe startup. [paper/src/main/java/io/github/toxicity188/viewel/paper/PaperViewel.java] (fixed)
- [DONE] #0026 Equipment wells are 39 pixels high. Loaded gear sits low and empty_28 scales to 56 pixels wide, forcing an undersized fallback. Inspect book and stat icon offsets too. [test-plugin/src/main/resources/journal/assets.yml] (fixed)
- [DONE] #0025 Korean MCTest screenshots show mixed baselines for 강화 and 추가 강화. New syllables are missing from the caption font. [test-plugin/src/main/resources/journal/caption.json] (fixed)
- ...and 22 older fixed issues not shown (`pjm search`, or `get_issue(issue_id)` via MCP)

## Decisions
- Stage 1 compiles typed declarations through the engine registry and routes Native, Canvas, and extension callbacks through the existing owner-thread session. [paper/src/main/java/io/github/toxicity188/viewel/paper/PaperViewel.java]
- An explicit anvil renderer uses the embedded upstream wrapper and a FoliaLib player executor. Paper 26.4 and Folia 26.3 support was observed. Invalid anvil forms or adapter failures are errors. Entity timers and standalone resource pack target contracts are unchanged. [paper/src/main/java/io/github/toxicity188/viewel/paper/PaperAnvil.java]
- Refactor: refactor: code style [api/src/main/java/io/github/toxicity188/viewel/animation/AnimationPlayback.java]
- Refactor: refactor: code formatting [api/src/main/java/io/github/toxicity188/viewel/Viewel.java]
- Use one host-owned declaration Gaml for compilation. Create a derived runtime binder only after engine creation for exact nested template types. Initial bundles and Java views share the first registry, while reload still replaces the entire registry.
- Breaking change: feat(api)!: support injected engines and providers [api/src/main/java/io/github/toxicity188/viewel/Viewel.java]
- Default SHOW contributes no assets. Evaluate HIDE only for the idle Dialog warning sprite. Preserve the vanilla highlighted and disabled states, native hit area, keyboard focus, tooltip and disconnect screen. No shader changes.
- Only the enhancement demo opts into input-free Dialog ALLOW_REOPEN. Commit the attempt once, then disarm its session fallback after a successful result presentation, without assuming client acknowledgement.
- Follow Lexel's MIT LICENSE_HEADER and signed publication to Maven Central and GitHub Packages. Publish only the three library modules for a stable tag matching project_version, keeping the release environment and Gradle release opt-in. [.github/workflows/release.yml]
- Use scan-order runs or RGB groups with a space-byte guard. Compact only completed Canvas hit strips and progress bars to avoid raster traversal. [docs/raster-verification/README.md]

## Notes
- Merge: Merge pull request #4 from toxicity188/integration/canvas-raster-animation
- New feature: feat: focus border [resource-pack/src/main/java/io/github/toxicity188/viewel/pack/FocusBorder.java]
- New feature: feat: font metrics [paper/src/main/java/io/github/toxicity188/viewel/paper/PaperCanvas.java]
- New feature: feat: font metrics [paper/src/main/java/io/github/toxicity188/viewel/paper/PaperCanvas.java]
- New feature: feat: focus border [resource-pack/src/main/java/io/github/toxicity188/viewel/pack/FocusBorder.java]
- New feature: feat(api): simplify view declarations and canvas resource assembly [api/src/main/java/io/github/toxicity188/viewel/animation/AnimationKey.java]
- New feature: feat(test-plugin): add equipment enhancement and align journal icons [test-plugin/src/main/java/io/github/toxicity188/viewel/demo/ContainerProbe.java]
- gotcha: Paper 26.3 build 273 starts the local run-mctest-26.3 fixture but reports newer global and world-defaults configs (32 > 31). Loopback login and pack application still worked. Keep these local files intact.
- New feature: feat: dialog warning [resource-pack/src/main/java/io/github/toxicity188/viewel/pack/ResourcePack.java]
- New feature: feat: refresh and fallback API [api/src/main/java/io/github/toxicity188/viewel/definition/ViewDefinition.java]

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
