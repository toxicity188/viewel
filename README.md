# Viewel

Viewel is a Java library for building player interfaces in Paper plugins. Define a view in Java or YAML, open it for a player, and use the session to handle actions, keep state, and navigate between screens.

## Install in your plugin

Use JDK 25 for the Paper integration. If the Viewel version you need is available on Maven Central, add the following to your Gradle Kotlin DSL build. The RedLance repository supplies the MochaFloats runtime.

```kotlin
repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://repo.redlance.org/public")
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:26.4.build.56-alpha")
    implementation("io.github.toxicity188.viewel:viewel-paper:1.0.0")
    implementation("io.github.toxicity188.itemel:itemel-paper:1.0.0")
}
```

Make Viewel and its runtime dependencies available to your plugin's class loader. Viewel starts when your plugin creates the engine. The Paper artifact bundles FoliaLib and AnvilGUI privately. See the [artifact and consumer checks](docs/verification.md) for local publication and packaging.

## Open your first dialog

Create the engine in `onEnable()` and store it in a plugin field. Pass the same Lexel instance to Itemel and Viewel.

```java
var lexel = Lexel.<Player>builder().localeProvider(Player::locale).create();
var itemel = PaperItemel.builder(lexel).create();
var profile = new ViewBuilder<Player, ItemStack>(lexel.parse("Profile"))
    .text((player, context) -> Component.text(player.getName()))
    .button(lexel.parse("Close"), ActionIntent.NORMAL, action -> action.session().close())
    .build();
var engine = PaperViewel.builder(this, lexel, itemel)
    .view("profile", profile)
    .create();
```

From a command or listener, call `engine.open(player, "profile")` on the player's owning thread. Use the primary thread on Paper and the player's entity scheduler on Folia. Call `engine.close()` in `onDisable()`.

## Define views in YAML

Save this bundle as `profile.yml`. It opens a profile dialog with a Close button.

```yaml
config-version: 1
views:
  profile:
    title: '<gold>Profile'
    body:
      - type: text
        text: {type: literal, value: 'Equipment'}
    buttons:
      - preset: close
```

Create the parser with `ViewelGaml.registerDefinitions(new GamlBuilder()).create()`. Read the file with `gaml.fromYaml(reader, ViewBundle.class)`, then pass the bundle to `engine.reload(bundle)`. Open the view by its ID as in the Java example. New sessions use the new bundle. Active sessions keep their original definitions.

Register text and item providers or Java callbacks on the Paper builder when your views need plugin data or actions. See the [YAML schema and provider examples](docs/schema.md) and the [Java API guide](docs/api-migration.md).

## Choose a presentation

| Presentation | Use it for | Setup |
| --- | --- | --- |
| Native dialog | Text, choices, and forms | Default renderer |
| Canvas | Resource-pack graphics, custom layouts, and clickable glyphs | Set `renderer: canvas` and configure the [Canvas layout](docs/canvas.md) |
| Chest | Read-only slots that display equipment or animated items | Configure the [container renderer](docs/container.md) |
| Anvil | Editing a short text value in the same session | Set `renderer: anvil` and configure the [Anvil form](docs/anvil.md) |

For Canvas graphics or raster tiles, use the [resource-pack compiler](docs/resource-pack.md). The standalone artifact is `io.github.toxicity188.viewel:viewel-resource-pack:1.0.0`. See [pack integration](docs/pack-integration.md) to merge assets into a pack you already ship.

## Manage state, actions, and updates

- **State and navigation.** Use `session.state()` for values shared across views and `session.locals()` for values scoped to the current frame. Navigate with push, replace, and back. Back keeps the current view at the root. Sessions allow up to 32 frames.
- **Forms and callbacks.** Viewel validates submitted inputs before invoking your action. Each displayed callback can run once and is tied to the player, session, and presentation revision. Closing or expiring a session retires its callbacks. Treat submitted values as literal text when displaying them, and validate them before using them in commands.
- **Refresh and animation.** State changes are coalesced on the player's owning thread. Native dialogs use full presentations. Use `session.refresh()` to request a visible update. The chest renderer can update changed slots in place. See [animation playback](docs/schema.md#named-animation-playback) for sampled frames and playback controls.
- **Threading.** Access player state on the owning thread. Folia can render sessions in separate regions concurrently, so keep shared providers and data thread-safe.

## Try the demo

Review the server EULA, then start the isolated server with `./gradlew :test-plugin:runServer`. Join with the `vieweltest.use` permission and try these commands.

- `/vieweltest` opens the RPG journal. Accept the resource pack to see the Canvas presentation.
- `/vieweltest container` opens a chest with live equipment and an animated item. Choose **Edit name** to try Anvil input.
- `/vieweltest raster` opens map tiles. Choose **Move player** to update the marker with the same applied pack.

The demo includes English and Korean views. See the [demo guide](test-plugin/README.md) and its [profile bundle](test-plugin/src/main/resources/profile.yml).

## Compatibility and verification

| Host | Observed client coverage |
| --- | --- |
| Paper 26.4 build 58 | Native and Canvas flows, chest updates, Anvil input, and resource-pack failure and reload |
| Paper 26.3 | Native Escape, inventory preservation, input editing, and explicit-action animation |
| Folia 26.3 build 30 | Native and Canvas navigation, independent sessions across regions, chest actions, and Anvil input |

The main build compiles against Paper 26.4 build 56 alpha. The platform-neutral API targets Java 21 bytecode. See the [client test record](docs/client-testing.md) for exact fixtures, test scope, and coverage limits.

## Build from source

Run the wrapper with JDK 25.

```sh
./gradlew clean test check build javadoc
```

On Windows, run `gradlew.bat clean test check build javadoc`.

## License

Viewel is licensed under the [MIT License](LICENSE.md).
