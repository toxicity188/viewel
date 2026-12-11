# Resource-pack compilation

`viewel-resource-pack` is a Java 21 library with no Paper dependency. Compile at plugin startup or reload. `AssetCatalog.register(builder)` installs the gaml adapters. Load a manifest, read its PNG regions and call `BitmapFont.compile`. Use `BitmapFont.plates` for independently sized cells. `NineSlice.tile` preserves corners and repeats the interior.

```java
var font = BitmapFont.compile("rpg", catalog.load(assetDirectory), 7);
byte[] archive = font.pack().zip(ResourcePack.Target.MC_26_4);
String revision = ResourcePack.sha1(archive);
```

The standalone ZIP has sorted entries, fixed timestamps and target-specific metadata. The default description is `Viewel`. Use `zip(target, description)` to customize it. Changing it changes the hash. Use `ResourcePack.Target.find(version)` for an exact release lookup. An unknown release returns an empty Optional. Asset-only exports omit pack.mcmeta. A generated target is not evidence of client compatibility. The example host builds in memory, writes a temporary ZIP and atomically replaces the content-addressed file. Its HTTP server binds to loopback. Normal Gradle builds never start it.

The host owns delivery. Offer the SHA-1 and a revision-specific UUID using Paper's resource-pack API. Admit Canvas only on `SUCCESSFULLY_LOADED` for that UUID; clear readiness on any other status or disconnect. A new session pins its registry and style. Old sessions lose Canvas eligibility when the old host closes. The demo command `/vieweltest pack-reload` builds a candidate before replacing the registry. Open the UI explicitly after accepting the pack.

See [asset limits](assets.md), [external pack integration](pack-integration.md) and [client verification](client-testing.md).

### Single-release targets

| Minecraft release | Resource format | Standalone pack metadata |
| --- | --- | --- |
| 1.21.6 | 63 | `pack_format: 63` |
| 1.21.7, 1.21.8 | 64 | `pack_format: 64` |
| 1.21.9, 1.21.10 | 69.0 | exact minimum and maximum |
| 1.21.11 | 75.0 | exact minimum and maximum |
| 26.1, 26.1.1, 26.1.2 | 84.0 | exact minimum and maximum |
| 26.2 | 88.0 | exact minimum and maximum |
| 26.3 | 97.1 | exact minimum and maximum |
| 26.4 | 104.0 | exact minimum and maximum |

Each release has its own enum value. Modern metadata writes both `min_format` and `max_format` as integer pairs, including a zero minor version. The table was checked against the `version.json` in each official client JAR. Selecting a target changes metadata only. Consumers must supply textures, fonts and components compatible with their clients. Minecraft 1.21.6 introduced dialogs. Paper's public dialog API starts in 1.21.7. The reference plugin declares API version 26.3.

To reproduce the mapping, select the exact release in [Mojang's version manifest](https://piston-meta.mojang.com/mc/game/version_manifest_v2.json), follow its client download, and read the root `version.json`. The legacy resource field is `pack_version.resource`. Newer JARs report `resource_major` and `resource_minor` there.

## Dynamic rasters

Compile a named font when building the host pack. Contribute its entries once alongside
the static sprite catalogs. Widths share the same font. Select the maximum required
row count for each pixel scale. Each font contains one atlas, one bitmap provider,
one signed-space provider and one private-use glyph per row. Fonts in the same
namespace with equal row capacity reference the same atlas across pixel scales.
Combine their pack maps with `merged(existing, ResourcePack.Collision.IDENTICAL)`
to keep one copy and reject conflicting content.

```java
var font = RasterFont.compile(Key.key("example", "map"), 32, 2, 0xe100);
font.catalog().pack().writeTo(sink);
var terrain = Raster.rgb(32, 16, terrainRgb);
var frame = terrain.overlay(Raster.image(markerImage), playerX, playerY);
var icon = font.render(frame);
Component contents = icon.component();
```

The top-left cell is (0, 0). Both axes accept 1–64 cells, scale accepts 1–15 logical
pixels, and the supplied row range must fit U+E100–U+F8FF. Arrays and images are
snapshotted. Overlay uses source-over blending and requires the foreground to fit.
Zero alpha leaves a gap. Other alpha values paint opaque RGB. Composite onto a
known background to preserve partial coverage. Each same-color horizontal run
shares one styled text component. Rendering visits at most 4096 cells and emits at
most one child per visible run plus one final cursor correction. The final advance
equals the full logical width, including empty columns. Configure the host layout
to reserve the reported height, since font ink can extend below a dialog text line.

In the test plugin, open `/vieweltest raster` and click **Move player**. The four
tiles share compiled fonts. Each click moves the marker and changes the land color.

`MeasuredComponent` is the Paper-independent contract for styled content with
a logical rectangle and final advance. Both `RasterFont.Rendered` and the Paper
item icon implement it. Raster runs set their own font and pixel colors, disable
text decorations and suppress inherited shadows to keep transparent cells and
cursor positions intact. Parent interaction events may still apply.
## Optional focus border shader

For Minecraft 1.21.6 through 26.4, a consumer can opt into a GUI shader overlay when building a pack.

```java
var target = ResourcePack.Target.MC_26_4;
var themed = pack.withHiddenFocusBorder(target);
byte[] archive = themed.zip(target);
```

Select the same target for compilation and ZIP export. Each ZIP includes one overlay,
named `viewel_focus_<major>`. The source interfaces were compared against the
versioned [MCAssets GUI shaders](https://mcasset.cloud/26.4/assets/minecraft/shaders/core/gui.fsh).

| Client | Format | GUI shader interface |
| --- | --- | --- |
| 1.21.6 | 63 | GLSL 150, inline transforms with LineWidth |
| 1.21.7–1.21.8 | 64 | Same source as 1.21.6 |
| 1.21.9–1.21.10 | 69 | GLSL 330, same transforms |
| 1.21.11–26.2 | 75, 84, 88 | GLSL 330, no LineWidth |
| 26.3 | 97.1 | Separate shader objects, TextureMat second |
| 26.4 | 104.0 | Separate shader objects, dynamictransforms include |

For legacy overlay metadata use e.g. `{"directory":"viewel_focus_63","formats":63}`.
For modern metadata set min and max to the exact target pair. The comparison
covers shader sources; historical versions have not been client-tested here.
For example, the 26.4 archive declares `viewel_focus_104` for exactly `[104,0]`. Its only
override is `assets/minecraft/shaders/core/gui.fsh` inside that directory. With
`toMap()`, `entries()`, `directory()` or `writeTo(sink)`, the host owns the metadata.
Append the following entry to the host's `overlays.entries` array and preserve existing entries.

```json
{"directory":"viewel_focus_104","min_format":[104,0],"max_format":[104,0]}
```

Use `themed.merged(existing, ResourcePack.Collision.FAIL)` to check host paths before
export. An existing base or other overlay GUI vertex/fragment shader can change the
interface or take precedence. Resolve such conflicts in the host pack or omit the
feature. A streaming sink cannot inspect another pack installed on the client.

The 26.4 fragment stage receives interpolated vertex color and a color modulator.
It has no widget, focus or screen identifier. This variant discards only exactly
opaque white vertex colors that remain opaque white after modulation, in addition
to vanilla's zero-alpha discard. This removes focus feedback in other dialog text
bodies and can hide matching untextured GUI decorations elsewhere. Keyboard users
may need that focus indicator. Keep the option disabled when visible focus matters.
The test plugin reads `hide-canvas-focus-border` from its config on pack reload.

The optional-overlay design was informed by Chubbyduck1's MIT-licensed Canvas
implementation. Viewel implements the 26.4 shader against the installed client
interface. [Canvas reference implementation](https://github.com/Chubbyduck1/Canvas/tree/2fd2f0eeaf36d4103dea260d0bcf014b0e8c3d59/canvas-pack/src/main/java/me/chubbyduck/canvas/pack)
