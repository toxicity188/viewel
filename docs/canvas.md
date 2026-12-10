# Canvas and native presentation

Set `renderer: canvas` on a view and declare its `canvas` scene. Keep its ordinary title, body, buttons, actions and inputs. Without the exact pack revision, the same template produces its native dialog. A form with input always uses the native editor. Omitting the renderer retains existing native behavior.

The Paper renderer projects resolved content into one text body using bitmap and space fonts. Both presenters use the same player session, frame, context, input validation and action dispatch. On a glyph click the server checks session identity, current frame, shown revision, pack eligibility and the current action condition. Frame suspension and back navigation preserve their original semantics.

Explicit refresh or navigation may replace the dialog. The server cannot establish general screen ownership or patch a portion of the client dialog. Invalidation and animation can advance server state without opening a screen. Unsubmitted native input and scroll position cannot be reconstructed after an explicit replacement. Animation frames become visible on a safe presentation.

See [layouts](layout.md), [widgets](widgets.md), [themes](themes.md) and the [seven-route profile bundle](../test-plugin/src/main/resources/profile.yml).

## Captions and alignment

Declare localized text under `canvas.captions` and reference it from a text element. Java builders accept the same scene with compiled caption templates. Rendered Adventure components retain their styles and hover data. Text alignment accepts `start`, `center` and `end`. Paper estimates styled runs using default-font advances. Custom fonts and fallback glyphs can differ. Long text obeys Minecraft line breaking. Keep dynamic descriptions within their slots. The native dialog centers a wider body around the logical scene to accommodate signed cursor movements. Native item bodies and anvil input use separate native widgets.
