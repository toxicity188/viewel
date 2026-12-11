# Choose a renderer

All renderers use the same logical view, session, and action validation. Set `renderer` on a YAML view or attach presentation settings to a Java template. A provider resolves renderer-specific settings during view compilation.

| Renderer | Use it for | Setup |
| --- | --- | --- |
| `native` | Text, items, choices, and forms | The default. Uses Paper Dialogs and requires no pack. |
| `canvas` | Positioned sprites, text, item icons, and clickable regions | Register a `PaperCanvas` and supply a matching applied pack. Uses a native Dialog as its host and falls back to native content when Canvas is unavailable. |
| `container` | Read-only equipment displays and item actions | Supply rows and slot projections. A matching pack can decorate the title. |
| `anvil` | A single text value entered in a vanilla Anvil | Supply exactly one text input, one Submit, and one Cancel. Pack decoration is optional. |

## Native and Canvas

Native layouts include notice, confirmation, and multi-action. Native and Canvas both require a full Dialog presentation to change the visible content. State, animation, and invalidation can advance while the existing Dialog stays on screen. An explicit presentation can reset scroll, focus, and unsent field text.

This complete Canvas bundle retains a title, body, and Close action for native fallback. Register the `rpg` theme as in the reference plugin. The two elements project the first body and first button.

```yaml
config-version: 1
views:
  profile:
    title: Profile
    renderer: canvas
    theme: rpg
    canvas:
      width: 176
      height: 45
      elements:
        - {type: text, x: 8, y: 9, width: 160, height: 9, index: 0}
        - {type: button, x: 8, y: 27, width: 160, height: 18, index: 0}
    body:
      - {type: text, text: '<gold>Character journal'}
    buttons:
      - {preset: close}
```

A Canvas form draws its scene as the Dialog body. Minecraft places the actual text boxes, controls, and buttons, so Canvas coordinates cannot place or style those widgets freely. Read the [Canvas guide](canvas.md) for coordinates, glyphs, and titles.

## Container and Anvil

The following bundle opens a one-row equipment display. Clicking its central item pushes a text editor, and Save or Escape returns to the chest. Register `example:save` from the [forms guide](sessions.md#state-and-navigation) before loading it.

```yaml
config-version: 1
views:
  profile:
    title: Journal
    renderer: container
    renderer-options:
      rows: 1
      slots:
        - {slot: 4, body: 0, button: 0}
    body:
      - {type: item, item: {material: 'minecraft:name_tag'}}
    buttons:
      - {label: Edit name, action: {type: push, target: rename}}
  rename:
    title: Edit name
    renderer: anvil
    inputs:
      - {type: text, id: nickname, label: Name, initial: {context: nickname}, max-length: 16}
    buttons:
      - {label: Save, action: {type: submit, action: {type: callback, id: 'example:save'}}}
      - {preset: back, label: Cancel}
```

Container slot indices are unique and zero-based within one to six top rows. Body, optional lore, and optional button indices refer to the **rendered** lists, so visibility and pagination can change what an index points to. Left and right clicks on mapped action slots are dispatched on the next owner-thread turn. Item movement is blocked throughout the menu, including the player's inventory and drags. [Container details](container.md)

The Anvil output slot submits literal text through the same validation as native forms. An explicit Anvil selection rejects invalid forms and reports adapter failures. The editor stays open on invalid input, and background refresh preserves the current draft. [Anvil details](anvil.md)

## Register a custom renderer

Register a namespaced provider before engine creation. This simple renderer shows a notice with a configured title prefix. It reports unavailable when the logical content includes a form, actions, or a body, so those views can use Native. Import `GamlBuilder`, `io.github.toxicity188.gaml.reflect.TypeToken`, Viewel's `render.Renderer` and `view.ViewContent`, and Paper's `io.papermc.paper.dialog.Dialog`, `io.papermc.paper.registry.data.dialog.DialogBase`, and `io.papermc.paper.registry.data.dialog.type.DialogType`.

```java
public record NoticeOptions(String prefix) {}
```

```java
builder.renderer("example:notice", new GamlBuilder().failOnUnknownProperties().create(),
    TypeToken.get(NoticeOptions.class), options -> new Renderer<Player, ItemStack>() {
        @Override
        public boolean available(Player player, ViewContent<Player, ItemStack> content) {
            return content.body().isEmpty() && content.inputs().isEmpty() && content.buttons().isEmpty();
        }

        @Override
        public Handle present(Request<Player, ItemStack> request) {
            var title = Component.text(options.prefix()).append(request.content().title());
            var base = DialogBase.builder(title).build();
            request.player().showDialog(Dialog.create(factory ->
                factory.empty().base(base).type(DialogType.notice())));
            return Handle.NONE;
        }
    });
```

```yaml
config-version: 1
views:
  profile:
    title: Profile
    renderer: 'example:notice'
    renderer-options:
      prefix: '[Journal] '
```

Put `NoticeOptions` inside your plugin class. The renderer provider binds the options and creates the renderer before opening a screen. Keep shared renderer state safe across Folia regions. Store per-presentation resources in the handle returned by `present`.

For interactive renderers, call `request.submit().accept(actor, index, rawFields, guard)` after `present` returns and on the owning thread. Pass the actual actor and the zero-based action index from that request. The engine checks ownership, revision, and guards, then validates submission fields. A request becomes stale when its revision is retired.

## Update an owned screen

Implement `Renderer.OwnedHandle` when the platform can prove that a specific presentation is still open. The engine can then call `Renderer.update(handle, request)` for the same renderer and frame. Validate and prepare the full candidate before writing any visible fields. Install the new request with the updated content. Return `false` before mutation when a replacement is required. If validation fails, leave the old revision and callbacks usable.

Implement `owns()` with a platform identity check. Implement `busy()` when a deferred interaction needs the old request to stay valid, and clear it before submitting the action. Disposal must be idempotent and affect only owned resources. Most owned renderers rearm callbacks after a consumed action. Override `refreshAfterAction()` if that policy does not suit your presentation.

The reference plugin's [ContainerProbe](../test-plugin/src/main/java/io/github/toxicity188/viewel/demo/ContainerProbe.java) implements these public interfaces by wrapping a container handle. Here is the delegation pattern without the probe's replay instrumentation:

```java
record OwnedRenderer(Renderer<Player, ItemStack> delegate) implements Renderer<Player, ItemStack> {
    @Override
    public boolean available(Player player, ViewContent<Player, ItemStack> content) {
        return delegate.available(player, content);
    }

    @Override
    public Handle present(Request<Player, ItemStack> request) {
        return new WrappedHandle((OwnedHandle) delegate.present(request));
    }

    @Override
    public boolean update(OwnedHandle handle, Request<Player, ItemStack> request) {
        return delegate.update(((WrappedHandle) handle).delegate(), request);
    }
}

record WrappedHandle(Renderer.OwnedHandle delegate) implements Renderer.OwnedHandle {
    @Override
    public boolean owns() {
        return delegate.owns();
    }

    @Override
    public boolean busy() {
        return delegate.busy();
    }

    @Override
    public boolean refreshAfterAction() {
        return delegate.refreshAfterAction();
    }

    @Override
    public void dispose() {
        delegate.dispose();
    }
}
```

Use this wrapper with a delegate whose `present` always returns an `OwnedHandle`. Pass the underlying handle back to the delegate's `update`. Run `/vieweltest container-probe` in a disposable test world to see the same menu animate and retain its callbacks during deferred interaction.
