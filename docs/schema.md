# Version 1 view bundles

Bind a file to `ViewBundle` through `ViewelGaml.registerDefinitions`. Pass the typed bundle to `engine.reload(bundle)`. A failed compile preserves the previous snapshot. A session holds its original snapshot across navigation.

```yaml
config-version: 1
fragments:
  heading:
    body: [{type: text, text: Profile}]
button-presets:
  home:
    label: Home
    action: {type: replace, target: profile}
views:
  profile:
    title: Profile
    body:
      - {type: include, fragment: heading}
      - {type: item, item: {material: 'minecraft:diamond'}}
      - {type: repeat, source: names, text: '[context:item]', page-size: 8}
    buttons:
      - {preset: previous-page}
      - {preset: next-page}
      - {preset: close}
```

A repeat reads a list from the render context. It exposes zero-based index and item in an iteration-local context. Pagination controls require one repeat in the view. Body fragments expand recursively. Expansion rejects cycles, depth above 32 and more than 1024 resulting body elements.

Use `visible-when: {context: ready, equals: true}` on body elements. Register providers on the Paper builder. A provider receives a detached payload once at compile time.

```java
builder.itemProvider("demo:held", node -> (player, context) -> player.getInventory().getItemInMainHand());
builder.textProvider("demo:name", node -> (player, context) -> Component.text(player.getName()));
builder.callback("demo:rename", action -> {
    var value = action.inputs().get("nickname", String.class).orElseThrow();
    action.session().state().set(new StateKey<>("nickname", String.class), value);
    action.session().back();
});
```

Reference the callback with `action: {type: submit, action: {type: callback, id: 'demo:rename'}}`. The displayed context is a shallow snapshot. Retrieve current state through the session. A sequence stops after a revision change or close. External effects are not rolled back.

Presentation supports notice, confirmation and multi-action layouts. Java and YAML forms support text, boolean, choice and number range. A choice uses an ordered mapping of option IDs to label definitions. Validation runs before dispatch. Every declared input is required. Drafts retain accepted submissions by frame.

Configure logical refresh with `refresh: {policy: interval, min-interval-ticks: 10}`. The engine samples interval views on a five-tick clock. A text animation body accepts `frames`, `ticks-per-frame` and `repetitions`. The frame clock pauses on push. Explicit refresh shows the current frame. Native dialogs do not receive unsolicited animation updates.

For async data, pass a caller-owned stage to `session.load(stage, receiver)`. Capture immutable data before starting work. The engine delivers Loading immediately and Ready or Error on the owner thread. Navigation invalidates pending delivery. Only one load per session is tracked.

Optional fields accept YAML null as omission. Missing text input length defaults to 32. Missing boolean input initial values default to false. A number range with no initial value uses its minimum. Explicit false and zero retain their values. Unknown record fields fail at binding with a YAML path. Serialization preserves declaration values and extension payloads. Formatting and comments may change.

An explicit button can set `intent: normal`, `submit` or `cancel`. A submit action requires submit intent. Back and close use cancel intent by default. Other version-one actions on a form validate inputs by default. Set normal intent to make a navigation or utility button ignore fields. Button order controls placement only.

Use `renderer: canvas` with `canvas` and optional `theme`. A namespaced renderer can consume `renderer-options`. The default renderer is native. [Renderer registration](api-migration.md#renderer-registration) See [chest containers](container.md) for the built-in container slot and pack options.
