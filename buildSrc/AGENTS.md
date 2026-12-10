# Viewel build instructions

Read the [root instructions](../AGENTS.md) first. Use these rules for the shared Gradle conventions, root build files, version catalog and publication setup. [Verification](../verification/AGENTS.md) covers artifact checks and independent consumers.

## 2. References and build
Inspect actual release artifacts, sources and API contracts, not just development branches:

- gaml: https://github.com/toxicity188/gaml — YAML tree, adapters, configuration updates and safe persistence.
- Lexel: https://github.com/toxicity188/lexel — `Lexel`, `Context`, `ComponentTemplate`, localized definitions, dictionary, text Molang and gaml adapter.
- Itemel: https://github.com/toxicity188/itemel — `Itemel<P,I>`, `ItemTemplate<P,I>`, declarations, item ownership and gaml binding.
- Paper: https://github.com/PaperMC/Paper ; https://docs.papermc.io/paper/dev/dialogs/ ; https://jd.papermc.io/paper/26.4/ — Dialog, response, custom click, audience and scheduler APIs.
- Adventure: https://github.com/PaperMC/adventure — Components, click/hover events, sound and audience.
- Dialog Engine: https://github.com/resourcepack-ai/dialog-engine — declarative dialogs, action and session examples.
- KaMenu: https://github.com/Katacr/KaMenu — navigation, timeout and dialog task ownership.
- okaeri-menu: https://github.com/OkaeriPoland/okaeri-menu — reactive data, loading/error states and refresh tests.
- Glyphwork: https://github.com/flyingfinger1/Glyphwork — inspect actual font, line composition, hit-testing, fallback and pack-generation implementations; verify 26.4 separately and respect licenses.
- BetterHUD: https://github.com/toxicity188/BetterHUD — WidthComponent, font/space/image composition and PackGenerator.
- BetterModel: https://github.com/toxicity188/BetterModel/tree/v3 — PackAssets, PackBuilder, PackResource, PackPath/Namespace and external pack lifecycle.
- DynamicUV: https://github.com/toxicity188/DynamicUV — portable namespace/resource/byte-output API and modern item models; not a font renderer or a required dependency.
- MCTest: https://mctest.coolerpromc.com/ ; https://mctest.coolerpromc.com/reference/tools — real client screenshots, structured screen queries and input; verify installed version and tool schema.
- AnvilGUI: https://github.com/WesJD/AnvilGUI — optional anvil input; check actual 26.4 and mapping support before use. The previously inspected tree had only `26_R1` and documented Spigot mapping requirements; do not infer compatibility from that.
- run-task: https://github.com/jpenilla/run-task ; resource-factory: https://github.com/jpenilla/resource-factory — test plugin tooling.

Gradle Kotlin DSL, wrapper, version catalog `gradle/libs.versions.toml` and `buildSrc` precompiled convention plugins. Pin resolved releases/builds where practical; identify snapshots and alpha dependencies honestly. JDK 25 toolchain; aim for Java 21 API bytecode and the lowest feasible Paper module bytecode, but do not claim Java 21 runtime compatibility if dependency variants or linkage require 25. Paper 26.4 is mandatory; assess earlier Dialog-capable Paper versions (including 26.3 and 1.21.7+ where feasible), verify actual host Adventure and Lexel/Itemel compatibility. No claim of support before native validation. No Spigot or Folia support claim without evidence.

`api` exposes necessary gaml, Lexel, Itemel and Adventure types, not Paper classes. `resource-pack` is pure Java and owns asset decoding, glyph/font generation, immutable resource output and metrics; no Paper dependency. `paper` depends on api and resource-pack as appropriate, uses Paper as host-provided, implements native and Canvas rendering and lifecycle. Keep dependency direction acyclic; place logical layout contracts in api and implementations where appropriate. `test-plugin` consumes public APIs and is not published. Use Vanniktech Maven Publish for `viewel-api`, `viewel-resource-pack` and `viewel-paper`, sources/Javadoc JARs, license/third-party notices and accurate POM/module metadata. No relocation of shared public API types. During Stage 1 retain the existing demo bridge; in Stage 2 integrate the verified AnvilGUI artifact privately into paper (section 24). When embedded, isolate/relocate only its private implementation, preserve reflection classes, notices and mapping requirements; never minimize blindly. Verify independent artifact consumers using both metadata and POM. Keep shared convention plugins small and module scripts specific.
