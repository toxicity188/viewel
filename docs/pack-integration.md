# Merging assets into another pack

`ResourcePack.writeTo` visits immutable entries in lexical path order. Use `entries()` to inspect them or `toMap()` for a defensive asset-only snapshot. Each entry exposes its pack-root path, exact byte count and a supplier returning a fresh byte array. Only namespaced font and texture files are exported. Standalone metadata is generated only by `zip(target)` and `zip(target, description)`.

For a host with an existing map, stage a candidate before making it visible:

```java
Map<String, byte[]> candidate = font.pack().merged(hostFiles, ResourcePack.Collision.FAIL);
```

`FAIL` rejects collisions, `KEEP` preserves the host file and `REPLACE` chooses the incoming asset. The original map and arrays remain owned by the host. Use a dedicated namespace. The compiler does not generate vanilla shaders or replace an external pack icon. `directory(path)` exports assets to a fresh directory under a trusted parent.

BetterModel's default overlay resolves paths from the pack root. After checking collisions against your host's reserved paths, its `PackAssets.add` adapter is:

```java
var assets = zipper.assets();
font.pack().export(entry -> assets.add(entry.path().split("/"), entry.expectedSize(), entry.supplier()));
```

For a BetterHUD-style Kotlin generation map, return a staged map to the owning pack pipeline:

```kotlin
fun mergeJournal(existing: Map<String, ByteArray>, journal: ResourcePack): Map<String, ByteArray> =
    journal.merged(existing, ResourcePack.Collision.FAIL)
```

Inside a host that already controls BetterHUD's generation stage, register the same entries before that stage drains its tasks. Validate collisions first because BetterHUD keeps the first task for a path:

```kotlin
journal.writeTo { entry ->
    PackGenerator.addTask(entry.path().split('/')) { entry.bytes() }
}
```

These are integration examples. Viewel has no runtime dependency on either host. The inspected source revisions were BetterModel `5d35efda`, BetterHUD `93a9c2b5` and DynamicUV `f79e56d`. Runtime integration inside these external plugins was not exercised.

The integrated Paper renderer accepts a revision-scoped title decoration. See [Anvil configuration and lifecycle](anvil.md).
