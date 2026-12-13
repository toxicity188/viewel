# Viewel

Viewel is a configuration-driven Minecraft UI framework for Paper and Folia. Build stateful, reactive interfaces with declarative YAML views and keep game logic in your plugin.

![Player Profile in Minecraft with a portrait, health and XP bars, and journal navigation](docs/screenshots/showcase/profile.png)

[Quick Start](#quick-start) · [User guide](docs/README.md) · [Run the demo](test-plugin/README.md)

## Overview

In the RPG journal above, a player can upgrade an item and see the new attack value in Stats. Both screens read the same session state. Each screen also has its own frame, so going back can restore a page selection without undoing the upgrade.

Viewel compiles YAML or Java declarations into reusable templates. When a player opens a view, providers read game data and actions call your plugin. You can change the layout, translations, or button order without rewriting the upgrade rules.

## Features

- **State and navigation.** Use `StateKey<T>` for typed session or frame state. `ComputedState` derives values from declared dependencies. Push a child view, replace the current frame, or go back.
- **Data binding.** gaml binds YAML to declarations and typed provider options. Lexel resolves localized text against the render `Context`. Itemel builds item templates for the same player and context.
- **One lifecycle.** Native Dialogs, pack-backed Canvas views, read-only Containers, and Anvil editors share navigation, actions, and cleanup. Inject existing engines, providers, and callbacks, or register a renderer through the SPI.
- **Visuals and motion.** Sample animation tracks and tweens on server ticks. The Java resource pack compiler builds fonts and sprites, supplies font metrics for layout, and lets Canvas draw dynamic rasters with the same applied pack.

## Showcase

These Minecraft 26.4 captures use the [reference plugin](test-plugin/README.md). Run `/vt fixture` for the sample profile above or `/vt` for your own stats. Accept the journal pack to see Canvas.

| Equipment Enhancement | Container |
| --- | --- |
| ![The forge halfway through a Dragon Sword upgrade](docs/screenshots/showcase/enhancement.png) | ![Read-only journal chest with equipment, name tag and close actions](docs/screenshots/showcase/container.png) |
| Select **Enhance** to spend two demo materials and watch the result. | Run `/vt container` to inspect live values in a chest. |
| **Anvil** | **Dynamic Raster** |
| ![Profile Editor using the vanilla Anvil text field](docs/screenshots/showcase/anvil.png) | ![Four raster maps showing the marker after a move](docs/screenshots/showcase/raster.png) |
| Select the name tag to edit your display name. | Run `/vt raster` and select **Move player** to move the markers. |

In the [64 × 64 raster benchmark](docs/raster-verification/README.md), grouping runs of the same color reduced the journal gem's Adventure JSON from 33,179 to 22,201 bytes (33%). The random RGB sample saved only 15 bytes. These figures measure serialized JSON. Network traffic was not measured.

## Quick Start

### Install

Use JDK 25 for Paper. Configure [GitHub Packages for Gradle or Maven](docs/installation.md) with `GITHUB_USERNAME` and `GITHUB_TOKEN` for Viewel, Itemel, Lexel, and gaml. The dependencies below bring in Lexel 1.1.0 and gaml 1.0.0.

The version shown matches this checkout. If it is not yet published, [build Viewel locally](docs/installation.md#use-a-local-build).

```kotlin
dependencies {
    compileOnly("io.papermc.paper:paper-api:26.4.build.56-alpha")
    implementation("io.github.toxicity188.viewel:viewel-paper:1.0.0")
    implementation("io.github.toxicity188.itemel:itemel-paper:1.1.0")
}
```

Bundle the implementation dependencies with your plugin or load them at runtime. The server supplies Paper. Viewel runs inside your plugin.

### Define a profile

Save this as `src/main/resources/profile.yml`. The default Native Dialog needs no resource pack. **Toggle details** reveals the player's XP level for this session.

```yaml
config-version: 1
views:
  profile:
    title: '<gold>Profile'
    body:
      - type: text
        text: {type: 'journal:player', prefix: 'Player: '}
      - type: text
        text: 'XP level: [context:level]'
        visible-when: {context: details, equals: true}
    buttons:
      - label: Toggle details
        action: {type: callback, id: 'journal:toggle'}
      - {preset: close}
```

### Bind data and actions

In `onEnable()`, pass your declaration binder, Lexel, and Itemel to the builder. Use the same Lexel instance for Itemel. Here `reader` reads the bundled YAML and `engine` is a `PaperViewel` field. The [complete plugin](docs/getting-started.md) includes initialization, imports, and the command.

```java
record Caption(String prefix) {}
var details = new StateKey<>("details", Boolean.class);
var builder = PaperViewel.builder(this, gaml, lexel, itemel);
builder.renderContext((player, state) -> state.with("level", player.getLevel()))
    .textProvider("journal:player", Caption.class, caption ->
        (player, context) -> Component.text(caption.prefix() + player.getName()))
    .callback("journal:toggle", action -> {
        var state = action.session().state();
        state.set(details, !state.get(details).orElse(false));
        action.session().refresh();
    });
engine = builder.create(Objects.requireNonNull(gaml.fromYaml(reader, ViewBundle.class)));
```

Viewel binds `Caption` when it compiles the bundle. The provider reads the player's name at render time. Each click changes typed session state and explicitly refreshes the Dialog so the visibility rule runs again.

Call `engine.open(player, "profile")` on the Paper main thread or the player's entity scheduler on Folia. Call `engine.close()` in `onDisable()`.

### Inject templates into services

For a named view, inject a reference that follows bundle reloads. For a self-contained view in your own configuration, bind a fixed template with the [engine's template binder](docs/schema.md#inject-providers-and-templates).

```java
var latest = engine.reference("profile"); // Resolves the current template on each get().
record Menu(ViewTemplate<Player, ItemStack> welcome) {}
var menu = Objects.requireNonNull(engine.templateGaml().fromYaml("""
    welcome:
      title: {type: 'journal:player', prefix: 'Welcome, '}
      buttons: [{preset: close}]
    """, Menu.class));
```

Open the inline view with `engine.open(player, menu.welcome())`.

## Documentation

- [User guide](docs/README.md) · [YAML and providers](docs/schema.md) · [Sessions, actions, and forms](docs/sessions.md)
- [Renderer SPI](docs/renderers.md) · [Canvas](docs/canvas.md) · [Animation](docs/animation.md) · [Resource packs](docs/resource-pack.md)
- [Demo YAML](test-plugin/src/main/resources/profile.yml) · [Java registrations](test-plugin/src/main/java/io/github/toxicity188/viewel/demo/ViewelTest.java)
- [Build verification](docs/verification.md) · [Client tests](docs/client-testing.md) · [Publishing](docs/installation.md#publishing)

## Compatibility

**Dialog refresh replaces the whole screen.** Paper cannot tell whether a Native or Canvas Dialog is still visible. The default `owned-only` policy lets state advance without unsolicited Dialog sends. [`allow-reopen`](docs/sessions.md#automatic-presentation) can reopen a dismissed Dialog, cover another UI, or reset focus and scroll. Background refresh skips active forms and editors. Server ticks do not guarantee smooth client animation.

**Pack effects can be global.** The [optional focus shader](docs/resource-pack.md#optional-focus-border-shader) can hide focus indicators on unrelated screens and conflict with other packs. The demo also hides the idle Dialog warning, which makes the disconnect control harder to find.

**Tested versions.** Paper 26.4 is the primary target. Paper 26.3 and Folia 26.3 have narrower client coverage. Folia 26.4, Spigot, and 1.21.x lack equivalent runtime verification. See the [compatibility matrix](docs/compatibility.md) for tested builds and separate pack targets.

## License

[MIT](LICENSE.md) · [Third-party notices](THIRD-PARTY.md)
