# Anvil configuration and lifecycle

Select the built-in Paper renderer on a view with a single text input, one submit intent and one cancel intent. Button order and input IDs are independent. An explicit anvil selection rejects unsupported forms and reports adapter failures. Select the native renderer explicitly for other forms. Hosts can supply an ordinary title without any pack.

```yaml
renderer: anvil
renderer-options: {theme: rpg, background: rename_panel}
```

The theme and background are an optional pair. The background names a title ornament in the host's PaperCanvas mapping. The renderer resolves it during compilation. A matching applied revision permits the styled glyph beside the localized title. A missing or mismatched revision uses the plain form title. The native input, slots, inventory and tooltips keep their vanilla positions. The journal adds one small transparent PNG and one codepoint to its existing asset catalog. It does not change vanilla textures.

For a code-built logical template, select the same provider:

```java
var settings = new Presentation.Extension<Player>("anvil", null);
var template = builder.build().withPresentation(settings, null);
engine.open(player, template, context);
```

A validated draft takes precedence over the initial text. The field accepts a literal string. Click the output to submit or press Escape to invoke cancel. Invalid input leaves the form open. The handle defers submission to the owner thread after closure. Foreign inventory replacement does not navigate back. Explicit refresh evaluates state and preserves the open edit. The generic input-provider SPI remains available for other workflows.

Paper embeds the pinned AnvilGUI snapshot under its private package. The built-in renderer was exercised on Paper 26.4 build 58 and Folia 26.3 build 30. The previous experimental textEditor builder hook has been removed.

## Verification on Paper 26.4 build 58

The final pack measured 47,018 bytes, 127 entries, one font and 176 bitmap glyphs (previously 46,613 bytes, 126 entries and 175 glyphs). The original codepoints remain in place. SHA-1 is `ec7512862c8cf78b0ffce79b07c60201f6f7a1a6`.

The native form and its localized title were captured in [English at scale 2](design-comparison/anvil-26.4-en.jpg) and [Korean at scale 3](design-comparison/anvil-26.4-ko.jpg). The title ornament is a separate Adventure sibling, so its font does not affect the localized text. The actual textbox and slots retain the native appearance. Run `compare-screens.mjs --anvil-only` or add `--korean --wide` on the corresponding client.

The English scenario exercised submit, cancel, invalid-input retry, Unicode, session replacement, disconnect, inventory comparison, shift-click, hotbar and offhand swap, and double-click on the input slot. Explicit refresh and invalidation preserved the draft. The packaged renderer passed the existing English Canvas scenario. Drag sequences, occupied cursor, external inventory replacement, disable during editing and revision changes during an active anvil form still need dedicated client coverage.

The journal uses a 176×166 background derived from the original Profile Editor design. [Original and actual framebuffer](design-comparison/alignment/rename-reference-client.png).

## Folia executor and container access

AnvilGUI's `1.10.13-20261012.033955-1` builder uses its Bukkit executor only when the caller omits `mainThreadExecutor`. Viewel injects an executor bound to the player. The owner thread opens the menu and validates the output click. Invalid clicks return a completed response. A valid click waits one entity tick to leave the inventory transaction. AnvilGUI then delivers the deferred response through the injected executor. The response verifies the top inventory, presentation revision and session ID before closing. The guarded submission runs after closure. Escape uses the cancel action. [Upstream executor change](https://github.com/WesJD/AnvilGUI/pull/260) and [handler implementation](https://github.com/WesJD/AnvilGUI/blob/6c15ec0e5ea1582953d63565d273b1ad23f793ac/api/src/main/java/net/wesjd/anvilgui/AnvilGUI.java).

The executor runs inline on the owning thread or submits work to the entity scheduler. A disabled host or an already retired scheduler rejects execution. Work that loses its owner after scheduling completes exceptionally when FoliaLib reports retirement. Viewel leaves preventClose disabled.

In Folia 26.3 build 30 (commit `4e39ccd`), `ContainerLevelAccess.create` captures the level and position. Reading a block requires a later operation on that access. `ItemCombinerMenu.stillValid` returns immediately when `checkReachable` is false. The wrapper sets this flag, computes its virtual output from the left slot, sets cost to zero, and overrides menu removal and container clearing. The listener cancels the vanilla output transaction. No origin-block access failure occurred on the tested open, rename, submit and close paths. Third-party listeners that inspect the backing block were outside this test. [Wrapper26_R1](https://github.com/WesJD/AnvilGUI/blob/6c15ec0e5ea1582953d63565d273b1ad23f793ac/26_R1/src/main/java/net/wesjd/anvilgui/version/Wrapper26_R1.java).

Two real MCTest clients opened simultaneous anvils 8,192 blocks apart, submitted different names and kept their session IDs. One teleported to x=16,384 before reopening. Both cancelled with Escape. Disconnecting one client retired its session and preserved both inventory snapshots and the other client's open anvil. Stopping the server with both editors open exercised plugin disable and inventory shutdown. A separate hot-disable on a running server was not part of this shutdown test.

## Renderer SPI example

The container demo pushes `rename-anvil`. Its compiled `PaperAnvil` receives a `Renderer.Request` and returns one editing handle. The handle owns its listeners and inventory until disposal. AnvilGUI output and Escape feed submit and cancel intents into the request's guarded submission. The session checks revision, fields and actor before running the shared callback. Save updates the nickname and pops the frame. The parent chest renders from the same session state.
