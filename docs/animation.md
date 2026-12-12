# Animation and playback

Use a track for keyframes and a tween to interpolate from one value to another. Playback runs on owner ticks and is sampled during logical renders. Frame playback pauses when a child frame or external input suspends it. Session-scoped playback (`scope: session`) keeps its clock across navigation for the same declaration.

## Define tracks and tweens in YAML

This view uses the built-in `smoothstep` easing. The numeric track runs continuously, and the tween reaches 100 at tick 20. Use Refresh to sample the current values in a native Dialog.

```yaml
config-version: 1
views:
  profile:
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
      - {type: tween, id: fill, from: 0, to: 100, duration: 20, easing: linear}
      - {type: text, text: 'Charge: [context:animation.charge.value]'}
      - {type: text, text: 'Fill: [context:animation.fill.value]'}
    buttons:
      - {label: Pause or resume, action: {type: animation, id: charge, operation: toggle}}
      - {label: Seek, action: {type: animation, id: charge, operation: seek, tick: 10}}
      - {preset: refresh}
      - {preset: close}
```

Set `ticks-per-frame` and `repetitions` explicitly. Text and item tracks compile frames through the normal providers. Number and sprite tracks publish context values. Bind a Canvas sprite using `@animation:ID` or point a progress widget at `animation.ID.progress`. Tracks expose `value`, `frame`, `elapsed`, `position`, `progress`, and `state` under `animation.ID`. Declare these keys as dependencies of any computed values that read them.

A tween can follow a numeric context `target` instead of a constant `to`. A target change starts a segment at the current interpolated value. Keep targets independent of animation output. A Paper builder can register its own easing with `builder.easing("example:square", t -> t * t)`. The curve takes normalized time and must return finite progress in [0, 1].

## Control playback in Java

Given a compiled `view` and the starter plugin's engine, attach a typed tween and sample it on the player's owner thread. Import `AnimationKey`, `AnimationTemplate`, and `AnimationPlayback` from Viewel's `animation` package.

```java
var charge = new AnimationKey<>("charge", Double.class);
var tween = AnimationTemplate.tween(0.0, 100.0, 20, AnimationTemplate.Easing.LINEAR,
    (from, to, progress) -> from + (to - from) * progress);
var session = engine.open(player, view.withAnimation(charge, tween));
session.animation(charge, AnimationPlayback.Operation.PAUSE, 0);
double pausedValue = session.animation(charge).orElseThrow().value();
```

Use `new Timeline<>(values, ticksPerFrame, repetitions)` inside an `AnimationTemplate` for a Java track. Use `AnimationTrack.following` for a Java tween with a changing target. `AnimationAction` exposes the same controls to Java buttons.

Start resumes a paused animation or restarts an ended one. Restart always returns to tick zero. Stop holds the final value. Seek accepts a nonnegative elapsed tick and clamps finite playback. Set `auto-start: false` to begin paused. A standalone `AnimationTemplate.playback()` also supports explicit tick sampling and control.

The reference plugin's `/vieweltest playback` fixture combines Itemel frames with computed playback labels and a progress strip. A chest can patch owned slots during playback. Native and Canvas Dialogs require explicit presentation by default. The demo's animated GUI atlas sprites follow the client clock and can animate without a Dialog resend. Their phase is independent of server playback.

## Equipment enhancement

In the [journal bundle](../test-plugin/src/main/resources/profile.yml), the profile opens the existing `animation` route. The Itemel sword and Lexel captions use session state. The following declarations belong to the same view.

```yaml
refresh: {policy: on-change, safety: allow-reopen}
body:
  - {type: tween, id: forge, from: 0, to: 1, duration: 60, easing: smoothstep, auto-start: false}
buttons:
  - label: '[context:forgeAction]'
    action: {type: callback, id: 'demo:enhance'}
```

An accepted attempt spends two of eight demo materials and records the server's result in one immutable session value. Normal attempts have equal odds. Success adds one level and two demo attack points. Failure preserves the level. The demo never writes the sword or materials into the player's inventory. Stats shows the committed demo values separately from live attributes.

The owner thread starts the tween after committing. Only this route opts into [automatic Dialog sends](sessions.md#automatic-presentation). The progress bar and status update every five ticks until the final result at tick 60. The Canvas button stays disabled during playback. The server also rejects duplicate attempts on Native. Open `/vieweltest fixture`, choose Enhance and wait for success. Repeat once for failure.

Back discards the frame's tween and keeps the committed balance. The demo matches the committed attempt and its visible outcome on the forge screen after a successful send. If the session ends first, its close callback logs the original result without charging again. This example uses session-only data and offers no durable delivery guarantee.

See the [English and Korean client captures](client-testing.md#equipment-enhancement-and-alignment).
