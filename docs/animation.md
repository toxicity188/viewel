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

The reference plugin's Showcase combines Itemel frames with computed playback labels and a progress strip. A chest can patch owned slots during playback. Native and Canvas Dialogs show server-sampled changes on an explicit presentation. The demo's animated GUI atlas sprites follow the client clock and can animate without a Dialog resend. Their phase is independent of server playback.
