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
