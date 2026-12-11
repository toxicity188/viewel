# Viewel

Viewel compiles reusable views and presents them as Paper dialogs. Views can opt into a resource-pack canvas with a native fallback. Both renderers share the same session, state, actions and input handling.

The optional `io.github.toxicity188.viewel:viewel-resource-pack:1.0.0` module compiles PNG regions into bitmap fonts and exports deterministic packs. See [resource packs](docs/resource-pack.md), [canvas layouts](docs/canvas.md), [external pack merging](docs/pack-integration.md) and [real-client verification](docs/client-testing.md). The [reference plugin](test-plugin/src/main/resources/profile.yml) provides seven routes in English and Korean.

Use Gradle coordinates `io.github.toxicity188.viewel:viewel-paper:1.0.0` and compile against the host Paper API. Supply the runtime libraries through your plugin class loader. The build targets JDK 25 and Paper 26.4 build 56 alpha. API classes target Java 21. Older hosts have not been validated.

```java
var profile = new ViewBuilder<Player, ItemStack>(lexel.parse("Profile"))
    .text((player, context) -> Component.text(player.getName()))
    .button(lexel.parse("Close"), ActionIntent.NORMAL, action -> action.session().close())
    .build();
var engine = PaperViewel.builder(plugin, lexel, itemel).view("profile", profile).create();
engine.open(player, "profile");
```

Use the player's owning thread for synchronous player and session APIs. On Folia use the entity scheduler. On Paper use the primary thread. Call `engine.close()` during shutdown. Itemel must retain the same Lexel instance. Use `session.state()` for shared values and `session.locals()` for frame-specific values. Navigation supports push, replace and back. Back at the root keeps the current frame. The stack admits 32 frames. Quit, disable and the five-minute session lifetime retire callbacks.

## YAML

```yaml
title: '<gold>Profile'
body:
  - type: text
    text: {type: literal, value: 'Equipment'}
buttons:
  - label: Details
    action: {type: push, target: details}
  - preset: close
```

Register definition adapters with `ViewelGaml.registerDefinitions(new GamlBuilder()).create()`. Read a bundle as `ViewBundle.class` and call `engine.reload(bundle)`. For one declaration, read `ViewDefinition.class` and call `engine.parse(definition)`. Active sessions retain their original registry. Register extension providers on the Paper builder. Each receives a detached payload with its dispatch field removed. [Version-one schema](docs/schema.md) · [Named animation playback](docs/schema.md#named-animation-playback) · [Java API and migration](docs/api-migration.md)

## Presentation and verification

State edits and explicit invalidation coalesce for logical evaluation every five ticks. Only navigation and explicit refresh send a dialog. A displayed callback is single-use and checks player identity, active session and revision. A validated text submission remains in the current frame. Never interpolate submitted data into commands or markup.

The native API provides full dialog presentation. The 26.3 MCTest client verified Escape, inventory preservation, input editing and explicit-action animation frames. See [client testing](docs/client-testing.md) for results and limits. Logical close retires callbacks. Closing an inventory-backed presentation checks the current top inventory first. The Paper module embeds the optional anvil renderer. Select it with `renderer: anvil`. See [Anvil configuration and lifecycle](docs/anvil.md). See the [measured journal comparison](docs/design-comparison/README.md).

Build with `./gradlew clean test check build javadoc`. Start the isolated demo with `./gradlew :test-plugin:runServer` after reviewing the server EULA. With permission `vieweltest.use`, run `/vieweltest` and accept the journal pack. The profile opens automatically when the client confirms the current pack. Later opens on the same connection use the loaded pack immediately. The demo is not a Maven publication.

### Paper and Folia ownership

The Paper artifact privately embeds FoliaLib 0.5.1 and AnvilGUI in separate relocated packages. Hosts install the ordinary Paper artifact. A single entity timer per active session handles dirty-state coalescing, async completion, interval evaluation and the 6,000-tick timeout. Independent regions can render concurrently. Hosts must use thread-safe providers for shared data and access player state on its owner thread. Engine shutdown invalidates outstanding callbacks immediately. If the plugin has already been disabled, shutdown skips foreign-region inventory access and lifecycle callbacks there.

Native navigation and a pack-backed Canvas profile-to-stats click were exercised on Folia 26.3. The anvil renderer injects a player-owned executor into the bundled AnvilGUI builder. Its real inventory, submit and cancel paths were exercised on Folia 26.3 and Paper 26.4. See [client verification](docs/client-testing.md#folia-region-verification) and [pack targets](docs/resource-pack.md#single-release-targets).

### Profile renderers

Use `/vieweltest profile` for the RPG journal. Its Profile Editor combines a bitmap header with a native text field and Save/Cancel actions. Use `/vieweltest container` for a chest with live equipment and an animated item. Open Edit name to edit the same session in an anvil. See [Canvas forms](docs/canvas.md#forms) and [chest slot configuration](docs/container.md).
