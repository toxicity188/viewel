# Compatibility and limits

## Server runtime and client evidence

The Paper artifact is built with JDK 25 against Paper API `26.4.build.56-alpha`. The platform-neutral API and standalone pack compiler target Java 21 bytecode. Server plugins use the host's Paper API. Use the appropriate server API and runtime for your plugin.

| Server runtime | Observed client coverage |
| --- | --- |
| Paper 26.4 build 64 | [Journal showcase](client-testing.md#readme-showcase), automatic forge progress, Container and Anvil interactions, and [raster comparisons](raster-verification/README.md). |
| Paper 26.4 build 58 | Native and Canvas journal flows, native forms, chest updates, Anvil editing, pack failure and reload, raster updates, font advances, and the optional focus shader. |
| Paper 26.3 build 273 stable | Native navigation, Escape, inventory preservation, input editing, and explicit-action animation in the 26.3 fixture. |
| Folia 26.3 build 30 | Independent sessions across regions, Native and Canvas navigation, chest actions, and Anvil input in the 26.3 fixture. |

Coverage is limited to the scenarios and builds in the [client test record](client-testing.md). Folia 26.4, Spigot, and 1.21.x servers lack equivalent runtime verification. The Folia runs use the separate `-Pmctest26_3` fixture. The Paper artifact embeds private copies of FoliaLib and AnvilGUI. Consumers use Viewel's public renderer and input APIs.

## Resource pack targets

`ResourcePack.Target` controls standalone ZIP metadata and, when requested, the target-specific focus shader. It does not guarantee that assets, components, a particular server integration, or an installed pack stack work on that version. See the [pack format table](resource-pack.md#single-release-targets) for exact releases from 1.21.6 through 26.4. Minecraft 26.4 is the reference for the default font metric snapshot.

## Presentation limits

- **Native and Canvas Dialogs.** The server lacks a general current-screen ownership check and an API to patch a visible Dialog. Logical invalidation and animation can advance without reopening it. An explicit replacement cannot restore unsubmitted input, scroll, focus, or pointer position.
- **Input layout.** Minecraft lays out native controls below the Canvas body and places Anvil inputs, outputs, and inventory slots. Canvas layout controls glyphs inside its body.
- **Fonts.** Font advances depend on the applied pack and client font options. Native TTF advance uses a Java2D estimate. Converted bitmap fonts use the generated glyph metrics. The documented 26.4 comparison measures advances, including mixed scripts and signed spaces, and does not establish TTF rasterization or ink bounds.
- **Containers.** One to six top rows present read-only projections of rendered body entries. Slot-only patches require verified ownership. Title changes can require a new menu. Vanilla movement is cancelled across the menu.
- **Focus shader.** The optional exact-format overlay replaces a global GUI shader. It cannot identify a Viewel screen or a specific focus rectangle. It can affect other screens and conflict with external shader overrides. Keep it off if visible focus or conflicting pack content matters.
