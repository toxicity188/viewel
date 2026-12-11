# Canvas and native presentation

Set `renderer: canvas` on a view and declare its `canvas` scene. Keep its ordinary title, body, buttons, actions and inputs. Without the exact pack revision, the same template produces its native dialog. A packed form keeps its glyph body and uses native controls for editing and submission. Omitting the renderer retains existing native behavior.

The Paper renderer projects resolved content into one text body using bitmap and space fonts. Both presenters use the same player session, frame, context, input validation and action dispatch. On a glyph click the server checks session identity, current frame, shown revision, pack eligibility and the current action condition. Frame suspension and back navigation preserve their original semantics.

Explicit refresh or navigation may replace the dialog. The server cannot establish general screen ownership or patch a portion of the client dialog. Invalidation and animation can advance server state without opening a screen. Unsubmitted native input and scroll position cannot be reconstructed after an explicit replacement. Animation frames become visible on a safe presentation.

See [layouts](layout.md), [widgets](widgets.md), [themes](themes.md) and the [seven-route profile bundle](../test-plugin/src/main/resources/profile.yml).

### Dialog header, footer and transitions

Set `canvas.show-title: false` when the scene already paints its title. The default is true.
This option clears the visible host title and preserves the external dialog label. The
client still allocates a header and exposes its warning button. Native fallback uses the
original title.

An input-free Canvas that allows Escape uses a dialog list with no entries or exit action.
A notice always contributes a dismissal button, and the multi-action codec requires at
least one action. The empty list leaves the glyph actions in the body. A scene that
disables Escape keeps the notice dismissal button. Forms keep their native action layout.

An input-free dialog list uses `after_action: none`. A glyph click keeps the current screen
while the server validates it. Navigation presents the destination directly. Only a guarded
explicit Close button dismisses this retained dialog. Background invalidation does not claim
ownership of a dialog. Identical host refreshes keep the displayed generation. A consumed
single-use action can require new callback bindings even when the pixels match. Repeating
Stop on a stopped timeline leaves the other controls and displayed revision intact.

Minecraft 26.4 still initializes a new screen for a replacement dialog. Its GUI can also
set the current screen again and synchronize the mouse with the window cursor. Paper
cannot patch the body in place or restore focus, scroll or a previous pointer coordinate.

## Captions and alignment

Declare localized text under `canvas.captions` and reference it from a text element. Java builders accept the same scene with compiled caption templates. Rendered Adventure components retain their styles and hover data. Text alignment accepts `start`, `center` and `end`. Paper measures styled runs against the pack's font metrics. Unregistered fonts use missing-glyph advances. Keep dynamic descriptions within their slots. The native dialog centers a wider body around the logical scene to accommodate signed cursor movements. Native item bodies and anvil input use separate native widgets.

### Client-side animation

Canvas text alignment uses a revision-scoped `PaperCanvas.SpriteCatalog.fontMetrics()`.
The default snapshot comes from the Minecraft 26.4 client and asset index 36 with
uniform and Japanese font switches off. A host can supply a replacement snapshot:

```java
var metrics = FontReader.compile(FontMetrics.vanilla26_4(), Key.key("example:labels"),
    jsonReader, assetPath -> Files.newInputStream(trustedPackRoot.resolve(assetPath)));
float advance = metrics.advance(Component.text("한日中").font(Key.key("example:labels")));
```

Compile references before their consumers. Supply unconditional provider lists for the
chosen client settings and trusted, bounded assets. Earlier providers win. Bitmap advance
uses the rightmost visible source column and the display scale. In 26.4 unihex uses integer
division for its normal advance and a half-pixel bold offset. Italic changes visible ink
without adding cursor advance. Native TTF uses a Java2D estimate; converted bitmap fonts
use the resulting image instead. Unknown glyphs use missing-glyph advance. Resolve
translations and supply explicit object or raster measurements before aligning them.
Text slots wrap at code-point boundaries within their nine-pixel rows. The last row
uses a styled ellipsis on overflow. This rule does not implement locale-specific word breaking.

On 26.4, a Canvas image can contain Adventure sprite objects referencing an animated sprite in Minecraft's GUI atlas. Each object advances eight GUI pixels. The journal compiles its icon tiles and progress strip into the existing pack under `textures/gui/sprites`, with PNG animation metadata. The client loops eight frames at ten client ticks per frame. It does not require a Dialog resend or a client mod.

The large showcase icon is a decorative sprite. The separate item slot uses the actual Itemel result and its tooltip. The client atlas clock is shared across presentations. Opening, resuming or restarting a view does not rewind the client atlas. Pause and Stop switch to a static server-sampled frame on the explicit action. The server timeline and the atlas may have different phases. Text, real item data and server-driven layout changes still require an explicit presentation.


## Forms

In Minecraft 26.4, `DialogScreen.init` creates the title header, adds each body element to a centered vertical layout, then appends input widgets with ten logical pixels of spacing. Multi-action dialogs append their action grid to the scrollable content. Confirmation dialogs use the native footer. The client controls widget placement and focus.

Viewel paints the scene as the glyph body and presents its logical buttons as native actions. Action elements contribute their activation guards. The form omits their glyph hitboxes. The native control set binds actions to input value getters at click time. Paper supplies the values in `DialogResponseView`. Save validates fields and Cancel ignores the draft. Text, boolean, single-option and number-range models use the same conversion as Native. Logical invalidation can evaluate providers while the unsubmitted form stays on screen. A consumed submission can present a fresh form for validation retry.

The demo uses a confirmation layout. Its second button and Escape invoke Cancel. Nicknames allow up to 16 characters. [Paper Dialog API](https://docs.papermc.io/paper/dev/dialogs/)

A pack host may override `PaperCanvas.SpriteCatalog.formButton(label)` to decorate native form actions. The default returns the supplied label. The journal test plugin provides its own gem glyph and spacing.

## Measured Canvas images and items

Declare a dynamic image with the ordinary Canvas image element. For example, the
map view places its double-scale tile as follows.

```yaml
- {type: image, x: 22, y: 18, width: 32, height: 32, sprite: map_double}
```

Implement `PaperCanvas.SpriteCatalog.measured(name, bounds, context)` to return a
`MeasuredComponent` for this sprite. Its component paints relative to the top
left. Its logical width drives horizontal alignment and its advance positions
the next run. The displayed context includes the current session's frame locals.
Return null to use the existing static sprite lookup. Keep the resolver free of
I/O and contribute all required fonts to the pack before opening the session.

The renderer omits a measured image whose declared ink would exceed the box.
For item slots, `PaperCanvas.SizedIcons` accepts any measured result, including
`RasterFont.Rendered`; the earlier `MeasuredIcons` and `Icon` APIs remain usable.
The slot checks the reported width, height and advance and reserves space for
the count. It can request one smaller height and checks the returned metrics
again. The count begins at or beyond the visible ink edge. An unsupported size leaves the slot and count empty. Measurements must
describe the entire drawing. Canvas requires a nonnegative advance and permits
one trailing cursor pixel beyond the box when there is no suffix, to account
for a bitmap glyph's unpainted spacing. Legacy unmeasured resolvers still use
the requested height and estimated ink width.

The `raster` view in the test plugin uses four image elements and a text provider
for the marker position. Its button invokes `demo:move-marker`, updates a frame
local, and explicitly refreshes the same session. Reopening the view starts at
position zero.
