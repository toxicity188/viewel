# Anvil configuration and lifecycle

Select the built-in Paper renderer on a view with a single text input, one submit intent and one cancel intent. Button order and input IDs are independent. The native dialog handles unsupported forms or unavailable adapters. Hosts can supply an ordinary title without any pack.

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

Paper embeds the pinned AnvilGUI snapshot under its private package. The tested runtime is Paper 26.4 build 58 with Minecraft 26.4. Other runtime versions use native input. The previous experimental textEditor builder hook has been removed.

## Verification on Paper 26.4 build 58

The final pack measured 47,018 bytes, 127 entries, one font and 176 bitmap glyphs (previously 46,613 bytes, 126 entries and 175 glyphs). The original codepoints remain in place. SHA-1 is `ec7512862c8cf78b0ffce79b07c60201f6f7a1a6`.

The native form and its localized title were captured in [English at scale 2](design-comparison/anvil-26.4-en.jpg) and [Korean at scale 3](design-comparison/anvil-26.4-ko.jpg). The title ornament is a separate Adventure sibling, so its font does not affect the localized text. The actual textbox and slots retain the native appearance. Run `compare-screens.mjs --anvil-only` or add `--korean --wide` on the corresponding client.

The English scenario exercised submit, cancel, invalid-input retry, Unicode, session replacement, disconnect, inventory comparison, shift-click, hotbar and offhand swap, and double-click on the input slot. Explicit refresh and invalidation preserved the draft. The packaged renderer passed the existing English Canvas scenario. Drag sequences, occupied cursor, external inventory replacement, disable during editing and revision changes during an active anvil form still need dedicated client coverage.

The updated test journal composes a transparent brass border with the title glyph and uses a dark localized heading on the light native panel. See the [native reference and actual framebuffer](design-comparison/alignment/rename-reference-client.png).
