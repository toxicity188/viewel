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

### Named animation playback

Use a named track when a view needs playback controls or multiple widgets need the same sampled value. The original finite text body (`type: animation`) keeps its existing syntax. The example below runs a meter repeatedly and lets the player pause or resume it.

```yaml
title: Charge
body:
  - type: track
    id: charge
    kind: number
    frames: [0, 100]
    ticks-per-frame: 20
    repetitions: 1
    loop: true
    easing: smoothstep
  - type: text
    text: 'Charge: [context:animation.charge.value]'
buttons:
  - label: Pause / resume
    action: {type: animation, id: charge, operation: toggle}
  - label: Jump to midpoint
    action: {type: animation, id: charge, operation: seek, tick: 10}
```

A cycle lasts `frames.size × ticks-per-frame × repetitions` owner ticks. The default easing is linear. Text and item frames compile through the registered Lexel and Itemel providers and emit a single body entry. A numeric track interpolates between adjacent keyframes with linear or smoothstep easing and holds the last value for its frame duration. A sprite track takes pack sprite names. Bind a Canvas image with `sprite: '@animation:icon'` and a progress widget with `value: animation.charge.progress`. Numeric and sprite tracks only contribute context values.

Each logical render samples every track once. Frame providers see the session state, local arguments, host render context and animation-independent computed values. All tracks use this same input snapshot. Computations that declare an animation key as a dependency, and their dependents, run after sampling. Declare dependencies explicitly. A tween target cannot depend on animation output directly or transitively. Ordinary item/text providers, computed state and Canvas widgets can then read `animation.ID.value`, `.frame` (zero-based), `.elapsed` (total played ticks), `.position` (cycle ticks), `.progress` (eased from 0 to 1) and `.state`. Reserve this key prefix for the engine. Progress reaches 1 on the last tick of a multi-tick cycle.

Playback starts on frame entry by default. Set `auto-start: false` to open at tick zero in state `PAUSED`. Start resumes a paused track or replays an ended one. Pause and resume affect a running or paused track respectively. Toggle restarts an ended track. Restart always starts at zero. Stop selects the final frame with state `STOPPED`; a finite run reaches `COMPLETED` naturally. Seek takes a nonnegative absolute tick, preserves a pause, and clamps at the end of finite playback.

```java
var template = new AnimationTemplate<>(new Timeline<>(List.of("idle", "ready"), 5, 2),
    true, AnimationTemplate.Easing.LINEAR);
var playback = template.playback();
playback.control(AnimationPlayback.Operation.PAUSE, 7, 0);
var paused = playback.sample(20); // "ready", elapsed 7, PAUSED
```

A numeric tween reaches its endpoint at exactly `duration` ticks. Supply either a constant `to` or a render-context `target`. When a target changes, the next sample starts a new segment from the current interpolated value. A completed tween runs again and a paused one remains paused. A stopped tween holds the new endpoint.

```yaml
body:
  - {type: tween, id: health, from: 0, target: playerHealth, duration: 20, easing: demo:square}
  - {type: text, text: 'Health: [context:animation.health.value]'}
```

Register the named easing on the Paper builder with `builder.easing("demo:square", t -> t * t)`. A curve receives normalized time and returns finite progress in the unit interval. Java can use arbitrary immutable value types with an interpolator. Register and query the same typed key:

```java
var health = new AnimationKey<>("health", Double.class);
var tween = AnimationTemplate.tween(0.0, 20.0, 20, t -> t * t,
    (from, to, t) -> from + (to - from) * t);
var animated = view.withAnimation(health, tween);
var session = engine.open(player, animated, Context.empty());
session.animation(health, AnimationPlayback.Operation.PAUSE, 0);
double value = session.animation(health).orElseThrow().value();
```

For callers of the earlier PR preview, replace `FrameAnimations.Value<P>` with a typed `BiFunction<P, Context, T>` and bind provider templates with `AnimationTrack.providers(template)`. Use `AnimationTrack.following(template, targetProvider)` to register a Java tween that follows state. Use `AnimationAction` for a Java button with the same control behavior as YAML.

Each session uses one existing five-tick scheduler. With the default `scope: frame`, push and external input freeze frame time. Back and input completion resume it. Replace and close discard frame playback. With `scope: session`, the same declaration retains its playback across navigation and input until the session closes. Its clock continues while hidden, and the next active evaluation samples the elapsed time. Distinct declarations and sessions have independent playback. Reloaded definitions apply to new sessions. Clock updates coalesce at the frame refresh interval. A paused or completed track requests no further clock-driven evaluations; an explicitly configured interval policy can still evaluate other data. Native and Canvas dialogs receive the logical state on an accepted interaction or explicit refresh. Clock updates alone cannot open a dialog or replace a text editor. A verified chest can update slots during playback at its refresh interval. A pending chest click retains its displayed action revision through dispatch. A no-op Java control leaves the view clean. Because Paper dialog actions dismiss the client screen, an accepted Native or Canvas control click receives one dialog response even when playback already matches.
