# projectmem - viewel

_Last updated: 2026-12-10_

## Project purpose
Viewel compiles reusable text-and-button views and presents them as native Paper dialogs. The platform-neutral API owns declarations, state and templates. The Paper module owns presentation, callbacks, session navigation and cleanup.

## Recent issues
- [OPEN] #0004 Isolated Windows client exited in nvoglv64.dll after successful 26.4 E2E and resource-pack reload checks [verification/mctest] (open)
  - Partial attempt: Relaunched the isolated client. Korean seven-route E2E and real failed-download recovery passed. Underlying native driver crash remains undiagnosed.
- [DONE] #0015 The default /vieweltest opened a native profile on a fresh connection even with the latest journal ZIP. The server log showed pack compilation and command execution without a pack offer or client load acknowledgement. [test-plugin/src/main/java/io/github/toxicity188/viewel/demo/ViewelTest.java] (fixed)
- [DONE] #0014 Paper build uses Gradle's deprecated configuration creation delegate, which is scheduled for removal in Gradle 10. [paper/build.gradle.kts:6] (fixed)
- [DONE] #0013 The first full 176x166 journal anvil background occluded the native text while item stacks remained visible on Minecraft 26.4. (fixed)
- [DONE] #0012 Framebuffer close-ups showed bottom-aligned button captions and top-aligned stat values. First Korean caption atlas changed the width of buttons and missed the left-edge click. (fixed)
- [DONE] #0011 Anvil title text inherited the bitmap decoration font in the first 26.4 framebuffer; letters appeared as missing glyph boxes. (fixed)
- [DONE] #0010 Public API Javadoc lacks record component and method contracts; Javadoc emits missing comment and tag warnings. [api/src/main/java/io/github/toxicity188/viewel] (fixed)
- [DONE] #0009 Canvas source node round-trip fails in gaml 1.0.0 for the flattened widget adapter [api/src/main/java/io/github/toxicity188/viewel/definition/ViewelGaml.java] (fixed)
- [DONE] #0008 Typed declaration port first build failed on PowerShell UTF-8 BOM and compiler initialization insertion [api/src/main/java/io/github/toxicity188/viewel/ViewDefinition.java] (fixed)
- [DONE] #0007 Stage 1 baseline: wrapper cannot download Gradle 9.9.3 in sandbox and MCTest endpoints are disconnected [gradle/wrapper/gradle-wrapper.properties] (fixed)
- [DONE] #0006 A 16x8 item icon requested at height 28 exceeded the Equipment slot width and painted over the Empty caption on the 26.4 client. (fixed)
- ...and 4 older fixed issues not shown (`pjm search`, or `get_issue(issue_id)` via MCP)

## Decisions
- Stage 1 compiles typed declarations through the engine registry and routes Native, Canvas, and extension callbacks through the existing owner-thread session. [paper/src/main/java/io/github/toxicity188/viewel/paper/PaperViewel.java]
- An explicit anvil renderer uses the embedded upstream wrapper and a FoliaLib player executor. Paper 26.4 and Folia 26.3 support was observed. Invalid anvil forms or adapter failures are errors. Entity timers and standalone resource pack target contracts are unchanged. [paper/src/main/java/io/github/toxicity188/viewel/paper/PaperAnvil.java]

## Notes
- gotcha: gaml 1.0.0 requires @YamlNullable on optional record components and rejects serializing the active adapter value under a second type as a cycle. [api/src/main/java/io/github/toxicity188/viewel/ViewelGaml.java]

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

## Open questions
- None logged yet.
