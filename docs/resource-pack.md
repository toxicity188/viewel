# Resource pack generation

Add `io.github.toxicity188.viewel:viewel-resource-pack:1.0.0` to a Java 21 or newer pack tool. This module generates assets without Paper. Compile once at startup or reload. In a server plugin, keep file and image processing outside the render path.

## Build a bitmap font

Keep `assets.yml` and its source PNGs together in a trusted directory. Give each sprite a stable private-use code point. This manifest uses `button.png` from the reference plugin's [journal assets](../test-plugin/src/main/resources/journal/).

```yaml
button: {png: button.png, codepoint: 57601}
```

This method loads the manifest and generates a standalone pack. Import `GamlBuilder`, `AssetCatalog`, `BitmapFont`, `ResourcePack`, `Files`, `Path`, `Objects`, and `IOException`.

```java
static String writePack(Path assets, Path destination) throws IOException {
    var gaml = AssetCatalog.register(new GamlBuilder()).create();
    try (var reader = Files.newBufferedReader(assets.resolve("assets.yml"))) {
        var catalog = Objects.requireNonNull(gaml.fromYaml(reader, AssetCatalog.class));
        var font = BitmapFont.compile("example", catalog.load(assets), 7);
        byte[] archive = font.pack().zip(ResourcePack.Target.MC_26_4, "Example journal");
        Files.write(destination, archive);
        return ResourcePack.sha1(archive);
    }
}
```

The final argument to `BitmapFont.compile` is ascent. Source cells, displayed height, and horizontal advance are separate measurements. See [bitmap assets](assets.md) for atlas regions, limits, and sizing.

Export uses sorted paths, fixed timestamps, and target-specific metadata. Serve the resulting archive and track its final SHA-1 and revision-specific pack identity. Mark a player ready only after a matching successful load. Clear or replace readiness when that pack is no longer applied or the player disconnects. Existing sessions pin their registry and style snapshot. A mismatched pack makes Canvas fall back to Native on the next presentation. Follow [JournalPack](../test-plugin/src/main/java/io/github/toxicity188/viewel/demo/JournalPack.java) for the complete compilation, hosting, and style setup.

Use [asset exports](pack-integration.md) to merge the generated files into a pack you already own.

## Single-release targets

| Minecraft release | Resource format | Standalone metadata |
| --- | --- | --- |
| 1.21.6 | 63 | `pack_format: 63` |
| 1.21.7, 1.21.8 | 64 | `pack_format: 64` |
| 1.21.9, 1.21.10 | 69.0 | Exact minimum and maximum |
| 1.21.11 | 75.0 | Exact minimum and maximum |
| 26.1, 26.1.1, 26.1.2 | 84.0 | Exact minimum and maximum |
| 26.2 | 88.0 | Exact minimum and maximum |
| 26.3 | 97.1 | Exact minimum and maximum |
| 26.4 | 104.0 | Exact minimum and maximum |

`ResourcePack.Target.find(version)` accepts an exact release string and returns an empty Optional for unknown releases. Modern metadata sets both `min_format` and `max_format` to the same integer pair. The table describes pack output. See [server compatibility](compatibility.md) for runtime and client evidence.

## Measure text

`FontMetrics.vanilla26_4()` uses the Minecraft 26.4 default font with uniform and Japanese variants disabled. Add bitmap metrics with `withBitmap`. For an existing pack, load the font JSON and its assets with `FontReader` before presenting the view. Compile reference fonts before fonts that use them and supply the providers for the client's actual font options. Earlier providers take precedence.

```java
static float labelWidth(Path packRoot, Reader json) throws IOException {
    var key = Key.key("example", "labels");
    var metrics = FontReader.compile(FontMetrics.vanilla26_4(), key, json,
        path -> Files.newInputStream(packRoot.resolve(path)));
    return metrics.advance(Component.text("한日中").font(key));
}
```

Use a trusted pack root, the reader for `assets/example/font/labels.json`, and imports from `java.io`, `java.nio.file`, Adventure, and Viewel's `pack` package. Supply the same metric snapshot through `PaperCanvas.SpriteCatalog.fontMetrics()`. Metrics report horizontal cursor advance. Italic ink can overhang it, unknown glyphs use missing-glyph advance, and native TTF uses a Java2D estimate. Resolve translatable text and provide explicit measurements for objects before aligning them.

## Draw dynamic rasters

Build the row font once and add its pack entries to the host pack. Render changing cell data as a component using the same applied font. The example prepares a map font and overlays a marker at cell (1, 0).

```java
var mapFont = RasterFont.compile(Key.key("example", "map"), 8, 2, 0xe100);
var terrain = Raster.rgb(2, 2, new int[] {0x336633, 0x336633, 0x225588, 0x225588});
var marker = Raster.argb(1, 1, new int[] {0xffffcc00});
var icon = mapFont.render(terrain.overlay(marker, 1, 0));
var layer = mapFont.catalog().pack();
```

`Raster` snapshots its source pixels. Both axes support 1–64 cells. `RasterFont` supports scales of 1–15 GUI pixels per cell, and its row glyphs must fit U+E100–U+F8FF. An overlay must fit its background. Transparent cells leave gaps. To preserve partial coverage, composite pixels onto a known background before drawing.

The `MeasuredComponent` result carries a component, its logical dimensions, and final cursor advance. A Canvas host can return it from `SpriteCatalog.measured` or `PaperCanvas.SizedIcons`. Reserve room for its full height. Fonts with the same namespace and row capacity can share atlas bytes. Use `Collision.IDENTICAL` to keep exact duplicates while rejecting conflicting content.

Try `/vieweltest raster`. Move the marker to update the view without generating another pack. [Actual raster captures](raster-verification/README.md)

## Dialog warning button

**Keep the default `SHOW` for public servers.** Minecraft puts a warning button beside the title of server dialogs. It tells players that a third party controls the content and provides a way to disconnect, even when Escape cannot dismiss the dialog. With `HIDE`, a player looking at the screen has no visible cue that the button exists. This makes the warning and the way out harder to find.

```java
var base = ResourcePack.builder().merge(font.pack()).build();
var pack = base.withDialogWarning(ResourcePack.DialogWarning.SHOW);
```

- Omitting the call or selecting `SHOW` returns the original assets. It never removes a host override. To revert a previous `HIDE`, rebuild from the original base and replace the active pack.
- `HIDE` contributes a transparent 20×20 PNG at `assets/minecraft/textures/gui/sprites/dialog/warning_button.png`. The change applies to **every dialog** using this sprite while the pack is active, including vanilla commands and other plugins. A resource pack cannot scope this to Viewel or an individual view.
- Only the idle sprite changes. Hover over the button beside the title or use Tab to focus it. The vanilla highlighted icon and tooltip appear. Click or press Enter to open the warning and choose Back or Disconnect. Disabled and highlighted assets stay untouched. No shader, server internals or packet changes are involved.

Generate the contribution once per pack. Duplicate paths fail during assembly. Use `pack.merged(host, ResourcePack.Collision.FAIL)` to detect another owner of this path before export. Check host overlays and other loaded packs separately. They can mask the warning or its focus feedback. Keep `SHOW` when you cannot verify those interactions.

The test plugin reads `dialog-warning: SHOW` or `dialog-warning: HIDE` on startup and pack reload. The optional focus shader is independent. See the [client checks](client-testing.md#dialog-warning-button) for tested versions and limits.

## Optional focus border shader

By default, the client draws its focus indicator. To opt in to the overlay, compile and export for the same exact target:

```java
var target = ResourcePack.Target.MC_26_4;
var themed = layer.withHiddenFocusBorder(target);
byte[] archive = themed.zip(target);
```

The ZIP declares a format-matched overlay at `viewel_focus_<major>`. For asset-only exports, add its entry to the host's `overlays.entries` and preserve existing entries. For 26.4, use:

```json
{"directory":"viewel_focus_104","min_format":[104,0],"max_format":[104,0]}
```

The overlay replaces Minecraft's global untextured GUI fragment shader. It discards fully opaque white fragments whose modulated color remains fully opaque white. The shader has no screen or widget identity, so it can also remove focus feedback or matching decorations outside Viewel. Review the host's base and overlay shader paths and any separately installed packs. Leave the option off when keyboard focus needs to stay visible or another pack owns that shader.

The demo reads `hide-canvas-focus-border` on pack reload. Shader interfaces were checked for the listed formats. The [26.4 comparison](client-testing.md#optional-focus-shader-comparison) records observed effects. The optional overlay was informed by the [MIT-licensed Canvas implementation](https://github.com/Chubbyduck1/Canvas/tree/2fd2f0eeaf36d4103dea260d0bcf014b0e8c3d59/canvas-pack/src/main/java/me/chubbyduck/canvas/pack).

## Compose a Canvas pack

Given the journal's loaded sprite manifest and a list of same-sized images, compile the assets once.

```java
var font = BitmapFont.compiler("demo")
    .sprites(sprites)
    .button(104, "button", "disabled", "selected")
    .segments("track", "progress")
    .compile();
var icons = font.components(Key.key("demo", "journal"));
var spark = GuiAnimation.compile(Key.key("demo", "spark"), frames, 2);
var pack = ResourcePack.builder().merge(font.pack()).merge(spark.pack()).build();
```

The compiler copies source pixels and preserves explicit manifest and sheet symbols. Use `sprite(id, image, height, ascent)` or `nineSlice(id, skin, border, width, height)` for automatic symbols. Sorted IDs take the first available code points in U+E100 through U+F8FF. Adding an earlier ID can change the assignment, so publish the glyph map and ZIP as one revision. A button includes a low-alpha second hit row. Segments cover powers of two from 1 through 128 pixels. The builder rejects duplicate paths at build time. Use `ResourcePack.merged` for an explicit host collision policy.

GUI frames must be multiples of eight pixels, with up to 256 frames and 1024 tiles per frame. Map each component in `spark.rows()` to a separate image row through the sprite catalog. The GUI atlas reads the generated PNG strips and their animation metadata. The client clock has no server-side completion callback.
