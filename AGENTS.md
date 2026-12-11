# Viewel — implementation specification and agent instructions

Read this file first, then the AGENTS.md for each area affected by a change. Use the index below to find numbered sections referenced by other files. For cross-module changes, read the instructions for every participating module. Sections 21–25 and the module-specific integration contracts refine the original requirements.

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

Project: `viewel`; group and base package: `io.github.toxicity188.viewel`; initial version `1.0.0`; MIT license. Primary target: Minecraft/Paper 26.4. Use `api`, `paper`, and non-published `test-plugin`; add a pure-Java `resource-pack` module for the compiler (publish `viewel-resource-pack`). Preserve existing module and artifact contracts. The library has no plugin descriptor, automatic bootstrap or standalone plugin lifecycle; the consumer initializes it with its Plugin and closes it on disable. Paper also provides an opt-in, read-only chest presentation for existing view bodies and actions. Anvil text input is an explicit Paper renderer extension (section 24). Keep the existing Native Dialog renderer as the default and add an opt-in resource-pack-backed Canvas renderer hosted in a native Dialog. This is a bounded logical-pixel scene, not an unrestricted HTML/GPU canvas. MCTest is development-only.

Communicate and report in Korean; code, identifiers, Javadoc, README and docs in English. Read repository instructions and existing code first, preserve user edits and conventions, implement the smallest cohesive solution, and verify actual released APIs before coding. Never modify upstream repositories, commit, push, release or publish remotely without explicit authorization.

## 13. Documentation and completion

README with installation, external plugin bootstrap and shutdown, minimal Java and YAML profile flow; docs for templates/schema, providers, session/state/navigation, reactive presentation and limitations, actions/presets, inputs, animation/async, gaml/reload, platform compatibility, packaging and test plugin. Public Javadoc must accurately state nullability, ownership, exception conditions, threading, callback lifetime, logical vs visible state and supported version capabilities. Include sample provider for third-party item and text, native input, preset and code-only callback, state/context sharing and equipment invalidation. Document safety defaults prominently: Native dialogs require full presentation and do not expose current-screen ownership. Preserve active Canvas and Anvil drafts through background refresh. Report compatibility at the level actually tested. Include actual support matrix and exact test levels. Do not promise all features on older versions or smooth client animation without evidence.

Implement functionality, not just skeletons. Preserve the working native vertical slice (compile -> open -> callback -> push/back -> input -> close), state/reactivity, providers, lists/animations/async, YAML/reload and test plugin. For the expansion, follow the vertical-slice and client acceptance gates in sections 14–20 before generalizing widgets. If an upstream contract blocks a feature, keep working independent features, choose a minimal supported alternative, and report the limitation. No upstream modifications or duplicate Molang implementation. Update this specification only for confirmed public-contract decisions, explain deviations. Final Korean report: modules and API, actual dependencies and versions, YAML examples, provider/action usage, state/navigation, refresh capability and client verification, animation/input/AnvilGUI status, compatibility matrix, test plugin, commands run and results, artifact metadata, remaining limitations and deviations. Do not report unexecuted tests as passed.

## 21. Integrated architecture

The public renderer SPI and the private AnvilGUI adapter are implemented. Sections 22–25 describe the resulting declaration, renderer and verification contracts. Extending the current implementation must preserve the Native and Canvas paths, the verified adapter mappings, and configuration version 1. Use the pinned dependency catalog and the module-specific instructions.

Dynamic raster pixels and row fonts belong to resource-pack. The Paper Canvas
consumes icon metrics, and the test plugin owns skin acquisition and map examples.
