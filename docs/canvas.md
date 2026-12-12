# Canvas

Canvas draws a positioned glyph scene inside a native Minecraft Dialog. Start with the [complete Canvas bundle](renderers.md#native-and-canvas). Declare ordinary body content and actions alongside the scene so the same view can fall back to Native when the pack is unavailable.

Register a `PaperCanvas` with the expected pack revision, a readiness check, and glyph and item resolvers. Follow [JournalPack](../test-plugin/src/main/java/io/github/toxicity188/viewel/demo/JournalPack.java) for a working setup. Supply the metric snapshot from the same pack revision. See [layouts](layout.md), [widgets](widgets.md), and the [RPG theme](themes.md).

## Dialog header, footer, and transitions

Use `canvas.show-title: false` when the scene draws its own title. The option hides the visible host title while keeping the external label. Minecraft still controls the Dialog's chrome and reserves header space. The native fallback uses the original title.

An input-free Canvas that allows Escape uses an empty dialog list, which leaves the glyph actions in the body. A scene that disables Escape uses a notice dismissal button. Glyph actions are checked against the session, displayed revision, matching applied pack, and current action guard.

On Paper, visible changes require a full Dialog send. A refresh can leave an identical presentation in place. Consuming a callback can require a new revision even if the picture is unchanged. Input-free views can opt into [automatic sends](sessions.md#automatic-presentation) with the risk of reopening a dismissed Dialog.

## Captions and forms

Declare localized templates under `canvas.captions` and refer to them by name from a text element. Align text at `start`, `center`, or `end`. Canvas uses font advances from the selected pack. Text wraps at code-point boundaries in nine-pixel rows and truncates the last row with a styled ellipsis.

Forms keep the Canvas scene as a Dialog body and present the logical controls and buttons through Minecraft. The client chooses field positions, scroll, focus, and action layout. Canvas action elements contribute guards, while the native buttons submit field values. Shared view validation handles the submission or cancellation. See the `rename` view in the [reference bundle](../test-plugin/src/main/resources/profile.yml).

A host can override `PaperCanvas.SpriteCatalog.formButton(label)` to decorate the label of a native form action. The default returns the label unchanged.

## Measured Canvas images and items

Implement `PaperCanvas.SpriteCatalog.measured(name, bounds, context)` to resolve an image from the displayed context. Return a `MeasuredComponent` relative to the element's top-left corner, or null for the normal sprite lookup. The result's width and height give its logical bounds. Its advance gives the final cursor position. Keep the resolver free of I/O and include its fonts in the pack before opening a view.

Use `PaperCanvas.SizedIcons` for measured item icons. Canvas reserves room for the stack count and can request a smaller icon when the first result does not fit. A result must fit the slot and have a nonnegative advance. For bitmap spacing, an image without a suffix can advance one trailing pixel beyond its box. Unsupported sizes leave the slot and count empty. Real items supply the tooltip.

The reference plugin's raster images read the marker from frame-local state. Its Move player action explicitly presents another sample using the same pack. Start with the [raster example](resource-pack.md#draw-dynamic-rasters).

## Build a mapping

```java
var style = PaperCanvas.builder(revision, applied, Key.key("demo", "journal"), font)
    .build((stack, height) -> resolveMeasuredIcon(stack, height));
```

Here `font` is a `BitmapFont.Result`, `applied` checks that exact revision, and the host resolves the owned stack into a measured icon. The builder supplies signed spaces, sprite lookup, bitmap advances and default 26.4 metrics. Use `sprites(catalog)` to supply a complete custom catalog including caption metrics and dynamic rasters. Existing constructors still accept independent functions.
