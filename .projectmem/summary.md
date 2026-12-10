# projectmem - viewel

_Last updated: 2026-12-10_

## Project purpose
Viewel compiles reusable text-and-button views and presents them as native Paper dialogs. The platform-neutral API owns declarations, state and templates. The Paper module owns presentation, callbacks, session navigation and cleanup.

## Recent issues
- [OPEN] #0004 Isolated Windows client exited in nvoglv64.dll after successful 26.4 E2E and resource-pack reload checks [verification/mctest] (open)
  - Partial attempt: Relaunched the isolated client. Korean seven-route E2E and real failed-download recovery passed. Underlying native driver crash remains undiagnosed.
- [DONE] #0006 A 16x8 item icon requested at height 28 exceeded the Equipment slot width and painted over the Empty caption on the 26.4 client. (fixed)
- [DONE] #0005 Canvas async Error wraps its status text and moves both button rows down 9 GUI pixels compared with Loading and Ready [docs/design-comparison/06-async-error-pair.jpg] (fixed)
- [DONE] #0003 Oversized bitmap source cell leaves journal background invisible on Minecraft 26.4 [resource-pack/BitmapFont] (fixed)
- [DONE] #0002 A native editor back preset validated required text and prevented cancellation after clearing the draft. [paper/src/main/java/io/github/toxicity188/viewel/paper/PaperViewel.java] (fixed)
- [DONE] #0001 Gradle validation found that test-plugin:jar omitted build dependencies for embedded project JARs. [test-plugin/build.gradle.kts] (fixed)

## Decisions
- No decisions logged yet.

## Notes
- No notes logged yet.

## Key files
- `26.4`
- `nvoglv64.dll`
- `compare-design.mjs`
- `20.59`
- `18.15`

## Open questions
- None logged yet.
