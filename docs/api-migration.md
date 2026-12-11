# Java API and migration

YAML bundles remain at `config-version: 1`. The public Java source and binary names changed. Recompile consumers and update imports before loading the new artifacts.

| Package under `io.github.toxicity188.viewel` | Classes moved from the root |
| --- | --- |
| `definition` | `ViewDefinition`, `ViewBundle`, `ViewelGaml` |
| `view` | `ViewBuilder`, `ViewTemplate`, `ViewContent` |
| `action` | `ActionContext`, plus new `ViewAction` and `ActionIntent` |
| `provider` | `TextProvider`, `ItemProvider`, `ActionProvider`, `ViewCompileContext` |
| `input` | `InputProvider`, plus new `InputValues` |
| `layout` | `CanvasLayout`, now with typed element projections |
| `session` | `ViewSession`, `ViewLifecycle`, `RefreshPolicy`, `SessionDiagnostics` |
| `state` | `ViewState`, `StateKey`, `ComputedState`, `LoadResult` |
| `animation` | `Timeline` |
| `render` | New presentation settings, renderer and provider contracts |

`Viewel` remains at the root. `PaperViewel` and `PaperCanvas` remain under `paper`. The standalone resource-pack API remains under `pack`. The compiler implementation lives in `internal`. Use the engine entry points for compilation.

## Loading and actions

- Replace `engine.reload(bundle.definitions())` with `engine.reload(bundle)`. The compiler resolves fragment and preset references before publishing the candidate. Active sessions pin the registry and pack mapping installed when they opened.
- Replace `ViewelGaml.compile(...)` with `engine.parse(definition)`. Register exact generic template binding with `ViewelGaml.registerTemplates(builder, engine::parse, token)` after registering definition bindings.
- Pass a compiled template to `engine.open(player, template, context)` or open a registered ID. Both use the same owner-thread session lifecycle.
- Return `ViewAction<P>` from action providers. Read `action.displayed()` for the rendered context, `action.inputs()` for the current validated submission, and `action.session().state()` for live state. Legacy two-argument Java builder lambdas still validate fields.
- Expect typed source and rendered Canvas elements. Text and item indices refer to the body after visibility and repeat expansion. Action indices refer to the rendered button list. Element origins align to a nine-pixel baseline. Register a themed `PaperCanvas` with the matching theme ID and host glyph mapping.

```java
import io.github.toxicity188.viewel.action.ActionIntent;
import io.github.toxicity188.viewel.view.ViewBuilder;

var view = new ViewBuilder<Player, ItemStack>(lexel.parse("Profile"))
    .button(lexel.parse("Close"), ActionIntent.CANCEL, action -> action.session().close())
    .build();
engine.open(player, view);
```

Custom text, item, action and renderer configuration crosses the binding boundary as detached gaml nodes. Built-in Lexel and Itemel payloads use the same boundary to preserve their own binding schemas. Callback arguments remain detached because the callback owns their structure. Use `ViewCompileContext.bind(gaml, payload, token)` to bind a provider-owned record with generic fields.

## Renderer registration

Register an extension with a stable namespaced ID. Provider compilation validates settings before publication. It must avoid opening screens or invoking session operations.

```java
public record NoticeSettings(String prefix) {}

builder.renderer("example:notice", new GamlBuilder().failOnUnknownProperties().create(),
    TypeToken.get(NoticeSettings.class), options -> new Renderer<Player, ItemStack>() {
        @Override
        public boolean available(Player player, ViewContent<Player, ItemStack> content) {
            return content.inputs().isEmpty() && content.buttons().isEmpty();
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
title: Profile
renderer: example:notice
renderer-options:
  prefix: "[Example] "
```

The engine rejects unknown renderer IDs. A renderer that reports unavailable uses native fallback. A Canvas presentation requires the matching applied pack revision. Canvas forms use native input fields and actions.

A renderer with controls must submit through the request using the actual actor, displayed action index and raw input values. The engine checks owner identity and revision, applies a current-context guard when present, validates fields and dispatches the action. Presentations can own a disposal handle. Release only resources for that presentation and require platform evidence before changing an owned screen during disposal. Native and Canvas sends provide no proof of ongoing client screen ownership. For these dialogs background invalidation evaluates logical state only. Explicit presentation transitions send screen updates.

The Paper artifact bundles AnvilGUI privately. The Anvil renderer resolves Submit and Cancel by intent and uses the shared validation and dispatch. It accepts a revision-scoped title decoration. See [Anvil configuration and lifecycle](anvil.md).

## Optional owned-screen updates

A custom renderer can return a `Renderer.OwnedHandle` when the platform can identify its current screen. Implement `owns()` using that platform identity. The engine calls `Renderer.update(handle, request)` on the owner thread for an eligible change to the same frame and renderer. Return true after installing the full candidate and its new request. Return false before mutation when the platform requires a replacement. On validation failure, keep the displayed revision and its callbacks intact. A lost handle cannot refresh a foreign screen.

A deferred interaction can report `busy()` until it runs against the original request. Release the busy flag before invoking the guarded submission. Disposal or navigation can still retire that request. The default owned handle refreshes after an action that consumes the revision without navigating. Override `refreshAfterAction()` to decline automatic rearming after an ordinary action. Existing renderers returning a plain `Handle` retain their presentation behavior.


## Named playback

Bind a reusable `AnimationTemplate<T>` with `ViewTemplate.withAnimation(key, template)`. A matching `AnimationKey<T>` gives the active session a checked sample. Use reference types such as `Double.class` for the key. An action can use `AnimationAction` for the same controls as YAML. The playback state belongs to the frame or session, according to the declaration's scope.

A `PaperCanvas.SpriteCatalog` can provide a measured sprite after the Canvas resolves its current animation frame. Implement `PaperCanvas.SizedIcons` to supply width, height and cursor advance for item renders. Both accept portable results such as `RasterFont.Rendered`. See [playback examples](schema.md#named-animation-playback) and [measured Canvas images](canvas.md#measured-canvas-images-and-items).
