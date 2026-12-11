# Viewel — implementation specification and agent instructions

Read this file first, then the AGENTS.md for each area affected by a change. Use the index below to find numbered sections referenced by other files. For cross-module changes, read the instructions for every participating module. Stage 1 and Stage 2 rules in sections 21–25 take precedence over earlier requirements.

## Instruction files



| Area | Ownership and sections |
| --- | --- |
| [api](api/AGENTS.md) | Platform-neutral model, state and action contracts, YAML compilation, Canvas layout and public package boundaries (3–5, 7–11, 17, 21.1, 22) |
| [paper](paper/AGENTS.md) | Native Dialog and Canvas presentation, pack readiness, renderer SPI and Stage 2 AnvilGUI integration (6, 14, 16, 18, 23, 24) |
| [resource-pack](resource-pack/AGENTS.md) | Pure Java pack compiler, glyphs, metrics, output and export (15–16) |
| [test-plugin](test-plugin/AGENTS.md) | Reference consumer, local pack hosting and RPG demo (12, 16, 19) |
| [buildSrc](buildSrc/AGENTS.md) | Shared conventions, dependencies, compatibility and publication (2). Also applies to root Gradle files and the version catalog. |
| [verification](verification/AGENTS.md) | Automated tests, independent consumers, MCTest and acceptance gates (12, 20, 25) |



Repository-wide scope, documentation and stage approval rules are below (1, 13, 21).

## 1. Purpose and scope

Viewel is a declarative, stateful, reactive Minecraft UI library built on gaml, Lexel and Itemel. It compiles YAML or Java declarations into reusable view templates and opens player-specific sessions. It owns navigation, state, rendering orchestration, input, actions, scheduling and lifecycle; it does not duplicate text, item or YAML engines.

Project: `viewel`; group and base package: `io.github.toxicity188.viewel`; initial version `1.0.0`; MIT license. Primary target: Minecraft/Paper 26.4. Use `api`, `paper`, and non-published `test-plugin`; add a pure-Java `resource-pack` module for the compiler (publish `viewel-resource-pack`). Preserve existing module and artifact contracts. The library has no plugin descriptor, automatic bootstrap or standalone plugin lifecycle; the consumer initializes it with its Plugin and closes it on disable. Paper also provides an opt-in, read-only chest presentation for existing view bodies and actions. Anvil text input is a bounded Paper renderer extension in Stage 2 only (sections 21–25). Keep the existing Native Dialog renderer as the default and add an opt-in resource-pack-backed Canvas renderer hosted in a native Dialog. This is a bounded logical-pixel scene, not an unrestricted HTML/GPU canvas. MCTest is development-only.

Communicate and report in Korean; code, identifiers, Javadoc, README and docs in English. Read repository instructions and existing code first, preserve user edits and conventions, implement the smallest cohesive solution, and verify actual released APIs before coding. Never modify upstream repositories, commit, push, release or publish remotely without explicit authorization.

## 13. Documentation and completion

README with installation, external plugin bootstrap and shutdown, minimal Java and YAML profile flow; docs for templates/schema, providers, session/state/navigation, reactive presentation and limitations, actions/presets, inputs, animation/async, gaml/reload, platform compatibility, packaging and test plugin. Public Javadoc must accurately state nullability, ownership, exception conditions, threading, callback lifetime, logical vs visible state and supported version capabilities. Include sample provider for third-party item and text, native input, preset and code-only callback, state/context sharing and equipment invalidation. Document safety defaults prominently: no general native partial refresh, no unsent input preservation, no unverified screen ownership, AnvilGUI Stage 2 integration only on verified runtime, with native fallback. Include actual support matrix and exact test levels. Do not promise all features on older versions or smooth client animation without evidence.

Implement functionality, not just skeletons. Preserve the working native vertical slice (compile -> open -> callback -> push/back -> input -> close), state/reactivity, providers, lists/animations/async, YAML/reload and test plugin. For the expansion, follow the vertical-slice and client acceptance gates in sections 14–20 before generalizing widgets. If an upstream contract blocks a feature, keep working independent features, choose a minimal supported alternative, and report the limitation. No upstream modifications or duplicate Molang implementation. Update this specification only for confirmed public-contract decisions, explain deviations. Final Korean report: modules and API, actual dependencies and versions, YAML examples, provider/action usage, state/navigation, refresh capability and client verification, animation/input/AnvilGUI status, compatibility matrix, test plugin, commands run and results, artifact metadata, remaining limitations and deviations. Do not report unexecuted tests as passed.

## 21. API refactoring and staged delivery (normative)

This is a follow-up to the working implementation at Viewel `master` commit `1d9883657ebec25126ea3d330a23ebc538fcbfaf`. Re-read the actual checkout and preserve later user changes. Sections 21–25 refine the earlier target contracts; where a conflict exists, these sections take precedence. Do not reimplement the existing Canvas or native vertical slice. The work is divided into two separately accepted stages. Stage 1 is API/package/data-model/compiler/renderer-SPI refactoring with behavior parity. Stage 2 is the AnvilGUI integration described in section 24. Stop after Stage 1, report results, and do not begin Stage 2 until the user explicitly requests it. No commits, pushes, publication or upstream edits without permission.

Observed baseline: `ViewDefinition` and `ViewBundle` wrap YamlMapping; `ViewBundle.definitions()` expands fragments and presets by manipulating trees; `ViewelGaml.compile` owns binding, validation, provider dispatch, inputs, actions, pagination and canvas compilation; `CanvasCompiler` reads tree nodes and `CanvasLayout.Element` combines nullable fields for unrelated kinds, with `rpg` hardcoded in its constructor. `ViewContent` nests body, input, button and layout models. `ViewBuilder` uses BiFunction/BiConsumer and a private ButtonTemplate. `ViewTemplate` has canvas/caption-specific decorators. `PaperViewel` owns the builder, registries, nested Session, scheduling, native and canvas presentation, input dispatch and a special TextEditor path. The demo registers `textEditor("nickname", ...)` and directly imports AnvilGUI; `Session.send()` selects the editor by the input ID and two-button order. The current catalog pins `net.wesjd:anvilgui:1.10.13-20261012.033955-1`, Paper `26.4.build.56-alpha`, and gaml/Lexel/Itemel 1.0.0. Verify these remain current in the checkout; do not upgrade dependencies merely to refactor.

Dynamic raster pixels and row fonts belong to resource-pack. The Paper Canvas
consumes icon metrics, and the test plugin owns skin acquisition and map examples.
