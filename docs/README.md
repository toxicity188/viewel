# Viewel user guide

[Installation](installation.md) covers GitHub Packages, Gradle, Maven, and packaging a plugin.

1. [Getting started](getting-started.md) opens the README profile from a command and shows a Java-only alternative.
2. [View bundles and providers](schema.md) covers gaml binding, Lexel, Itemel, custom providers, and reusable declarations.
3. [Sessions, actions, and forms](sessions.md) covers navigation, state, computed values, input, and asynchronous data.
4. [Animation and playback](animation.md) covers tracks, tweens, easing, and presentation timing.
5. [Renderers](renderers.md) compares the built-ins and explains custom renderers and owned updates.
6. [Resource packs](resource-pack.md) covers bitmap assets, font metrics, dynamic rasters, external pack integration, and the optional focus shader.
7. [Compatibility and limits](compatibility.md) distinguishes server coverage from pack targets.

The [reference plugin](../test-plugin/README.md) ties these APIs together in a playable RPG journal. Its [YAML bundle](../test-plugin/src/main/resources/profile.yml) defines the screens and its [plugin class](../test-plugin/src/main/java/io/github/toxicity188/viewel/demo/ViewelTest.java) registers the providers and callbacks.

See [Java declaration shortcuts](api-migration.md#java-declaration-shortcuts) for typed keys, fixed items and presentation edits.

## Development records

[Build and artifact verification](verification.md), [client test results](client-testing.md), [Anvil verification](history/anvil-verification.md), [visual comparisons](design-comparison/README.md), [animation measurements](animation-verification/README.md), [raster measurements](raster-verification/README.md), and [pre-release API migration](history/api-migration.md).
