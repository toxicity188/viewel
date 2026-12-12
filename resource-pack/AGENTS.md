# Viewel resource-pack instructions

Read the [root instructions](../AGENTS.md) first. This module owns pure Java asset compilation and portable pack output. [Paper](../paper/AGENTS.md) owns loaded-pack readiness and [test-plugin](../test-plugin/AGENTS.md) owns demo hosting, both under section 16. See [verification](../verification/AGENTS.md) for the pack checks in section 20.

## 15. Assets, glyphs and resource-pack compiler

Input roots: consumer-supplied Path or classpath/resource source (no dependence on a plugin data folder in the pure compiler). Support declarative `assets.yml`, `themes/*.yml`, `assets/**/*.png`, optional licensed fonts and view bundles. Resolve paths within the supplied root, normalize namespace/resource IDs, reject absolute/traversal/backslash paths, symlink escapes, duplicate IDs and invalid images. Limit encoded size, decoded pixel count, atlas size, total glyphs/providers, vertical range, entries and total bytes; expose documented bounds, validate before allocation, report source path and asset ID. Close all streams. No network asset loading at render. Do not redistribute Mojang assets or third-party fonts without permission; reference client-provided resources only where verified. Demo art must be original or have explicit license/attribution.

Compile PNGs into deterministic bitmap font providers, optionally atlases grouped by cell dimensions and ascent/height. Track actual Minecraft advance (including transparent edges, scale, spacing, bold/italic effects where applicable) and logical visual rectangle separately from texture dimensions. Use namespaced fonts and private-use Unicode code points, code-point-safe iteration, stable allocation sorted by IDs/variant keys, bounded finite variant sets; avoid collisions with space/hit glyphs and within each font. Use positive and negative space advances (bounded decomposition, e.g. powers of two) for horizontal positioning. Vertical positioning uses verified bitmap height/ascent and text line offsets; reuse bounded variants rather than a font per player or every possible layout coordinate. Preserve styled Adventure Components, Unicode and localized Korean/English. Use a measured font metrics registry (including consumer-provided font metrics and vanilla glyph widths where available); document limitations for unknown fonts, client resource overrides, bidi/combining glyphs and non-text components. Never flatten all Components to plain text to compute width. For unknown metrics use explicit size/overflow policy or native fallback. Test actual client text centering and wrapping, not Java AWT width as a substitute for Minecraft metrics.

Compile image/sprite, sprite sheets/frame indexes, panel/button nine-slice (fixed corners, tiled/stretched edges and center, explicit border insets), progress-bar tracks/fill, item-slot backgrounds, icon and theme variants. Prefer sharing sprites and atlas regions; bound any precomputed width/height variants. Do not generate glyphs or packs per render, per player, per state value or per animation frame at runtime. Dynamic bars use bounded precompiled fill segments or supported composition, not arbitrary runtime image generation. If custom TTF/OTF or native font reference requires different providers, verify the actual format and font license and document supported ranges; font/texture animation `.mcmeta` is optional only after client proof. No global vanilla GUI or shader overrides by default.

Suggested source schema (adapt exact names to existing compiler conventions and document them):

```yaml
namespace: example_ui
images:
  attack: {file: icons/attack.png, width: 16, height: 16}
  portrait-frame: {file: panels/portrait.png}
nine-slice:
  panel: {file: panels/parchment.png, border: 6}
  button: {file: buttons/normal.png, border: 4}
  selected: {file: buttons/selected.png, border: 4}
fonts:
  title: {file: fonts/title.ttf, size: 12}
```

Produce immutable `CompiledResourcePack` (name may follow current conventions) with resource entries, asset/glyph/metric mapping, target version/format and stable content revision. Pure compiler is usable without Minecraft runtime; platform-specific format/capability data is supplied explicitly. Separate source assets from generated files. In-memory bytes are defensively owned; lazy suppliers must be repeatable, deterministic and independent of closed streams. Report font/provider/glyph count, atlas dimensions and pack size; cache by input hash and target settings, never by player. Detect incomplete or invalid output before publishing a candidate; keep prior good output on failure.

## 16. External pack pipeline, export and client delivery

Follow DynamicUV's portable resource-output approach, BetterModel `PackResource`/`PackBuilder` path + estimated size + Supplier contract, and BetterHUD `PackGenerator` map output. These are reference contracts, not mandatory runtime dependencies. Expose a public path + bytes/supplier `PackEntry`/`PackSink` API, `entries()`, `toMap()` (defensive byte copies), `writeTo(PackSink)`, directory export and standalone ZIP export. Paths are normalized pack-relative POSIX names; use standard `assets/<namespace>/font/...`, `textures/...`, optionally `models/` and `items/` only if needed by verified assets. Provide a separate asset-only contribution mode without root `pack.mcmeta`/`pack.png`; host pack owns metadata, overlay version ranges and final archive. Standalone ZIP generates correct version-specific `pack.mcmeta` using actual 26.4 format; do not assume one integer format fits all versions. Preserve host metadata and overlays; no silently concatenated incompatible provider arrays. Duplicate identical bytes can deduplicate; different bytes at the same path fail by default, with an explicit conflict policy if offered. A sink cannot infer external collisions unless given existing entries: document responsibility and provide merge validation over maps/entries. Do not blindly replace `assets/minecraft/` files. Stable ZIP order/timestamps and content hash; safe export paths, bounded ZIP entries/bytes, atomic replacement where possible. Verify exported entries and ZIP directory structure. Provide a BetterModel adapter example using `PackAssets.add(path, estimatedSize, supplier)` and BetterHUD-style Map example; inspect real overload and lifecycle before claiming direct integration. Unit-test mock sink and conflicts; optional actual integration only if available and separately report.

### Release metadata

Use exact release identifiers when selecting a target. Minecraft 1.21.6 through 1.21.8 use the integer pack format. Later supported releases use exact major/minor bounds. Only standalone ZIP export owns pack.mcmeta. Client format support is independent of server API compatibility.

Compile bounded RasterFont row masks once per font key and scale. Keep pixel snapshots and runtime Adventure composition independent of Paper. Test cursor movement across transparent rows and the final right edge.

Keep MeasuredComponent independent of Paper. Test maximum-size rasters under a decorated parent and measure rendering separately from serialization.

### Fluent compilation

Reserve manifest and sheet code points before allocating automatic bitmap symbols in sorted ID order. Keep the 256-sprite limit, spacing range and bitmap metrics. Compile GUI animations into eight-pixel tiles and detached PNG and metadata assets at pack build time. Reject duplicate pack paths by default.
