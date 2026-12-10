# Resource-pack compilation

`viewel-resource-pack` is a Java 21 library with no Paper dependency. Compile at plugin startup or reload. `AssetCatalog.register(builder)` installs the gaml adapters. Load a manifest, read its PNG regions and call `BitmapFont.compile`. Use `BitmapFont.plates` for independently sized cells. `NineSlice.tile` preserves corners and repeats the interior.

```java
var font = BitmapFont.compile("rpg", catalog.load(assetDirectory), 7);
byte[] archive = font.pack().zip(ResourcePack.Target.MC_26_4);
String revision = ResourcePack.sha1(archive);
```

The standalone ZIP has sorted entries, fixed timestamps and target-specific metadata. Targets 26.3 and 26.4 use formats [97,1] and [104,0] respectively. A generated target is not evidence of client compatibility. The example host builds in memory, writes a temporary ZIP and atomically replaces the content-addressed file. Its HTTP server binds to loopback. Normal Gradle builds never start it.

The host owns delivery. Offer the SHA-1 and a revision-specific UUID using Paper's resource-pack API. Admit Canvas only on `SUCCESSFULLY_LOADED` for that UUID; clear readiness on any other status or disconnect. A new session pins its registry and style. Old sessions lose Canvas eligibility when the old host closes. The demo command `/vieweltest pack-reload` builds a candidate before replacing the registry. Open the UI explicitly after accepting the pack.

See [asset limits](assets.md), [external pack integration](pack-integration.md) and [client verification](client-testing.md).
