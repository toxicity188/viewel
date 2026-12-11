package io.github.toxicity188.viewel.animation;

import io.github.toxicity188.lexel.context.Context;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Named playback instances owned by one navigation frame. All methods run on its owner thread.
 * @param <P> render owner type
 */
public final class FrameAnimations<P> {
    /**
     * Compiled provider for one keyframe.
     * @param <P> render owner type
     */
    @FunctionalInterface
    public interface Value<P> {
        /**
         * Builds a non-null value for this render.
         * @param player render owner
         * @param context frame state snapshot
         * @return a render-owned value
         */
        Object build(P player, Context context);
    }

    private final Map<String, AnimationPlayback<Value<P>>> tracks = new LinkedHashMap<>();
    private boolean advancing;
    private boolean suspended;
    private long elapsed;
    private long resumed;

    /**
     * Creates fresh playback state for shared provider templates.
     * @param templates named frame value providers, compiled before opening the frame
     */
    public FrameAnimations(Map<String, AnimationTemplate<Value<P>>> templates) {
        this(templates, 0);
    }

    /**
     * Creates playback anchored at the frame's opening tick.
     * @param templates named definitions
     * @param tick session clock when the frame opens
     */
    public FrameAnimations(Map<String, AnimationTemplate<Value<P>>> templates, long tick) {
        resumed = tick;
        templates.forEach((id, template) -> tracks.put(id, template.playback()));
    }

    /**
     * Reads the active time accumulated by this frame.
     * @param tick session clock
     * @return frame ticks excluding suspension
     */
    public long frameTicks(long tick) {
        return suspended ? elapsed : elapsed + (tick - resumed);
    }

    /**
     * Freezes the frame clock during navigation or external input.
     * @param tick session clock
     */
    public void suspend(long tick) {
        elapsed = frameTicks(tick);
        suspended = true;
    }

    /**
     * Continues the frozen frame clock after returning.
     * @param tick session clock
     */
    public void resume(long tick) {
        if (!suspended) return;
        resumed = tick;
        suspended = false;
    }

    /**
     * Checks whether clock changes alone warrant another evaluation.
     * @return whether a track was playing at the last sample on the active frame
     */
    public boolean advancing() {
        return advancing && !suspended;
    }

    /**
     * Controls a named animation at a frame tick.
     * @param id declared track name
     * @param operation playback command
     * @param tick frame clock
     * @param target seek offset
     * @return whether playback timing or state changed
     */
    public boolean control(String id, AnimationPlayback.Operation operation, long tick, long target) {
        var track = tracks.get(id);
        if (track == null) throw new IllegalArgumentException("Unknown animation: " + id);
        return track.control(operation, tick, target);
    }

    /**
     * Samples one track independently of a view render.
     * @param id local animation ID
     * @param player render owner
     * @param context frame state and locals
     * @param tick current frame clock
     * @return resolved value and timing, or empty for an unknown track
     */
    public Optional<AnimationPlayback.Sample<Object>> sample(String id, P player, Context context, long tick) {
        return Optional.ofNullable(tracks.get(id)).map(track -> resolve(track, player, context, tick));
    }

    private AnimationPlayback.Sample<Object> resolve(AnimationPlayback<Value<P>> track, P player, Context context, long tick) {
        var sample = track.sample(tick);
        var value = Objects.requireNonNull(sample.value().build(player, context));
        return new AnimationPlayback.Sample<>(value, sample.frame(), sample.elapsed(), sample.position(), sample.progress(), sample.state());
    }

    /**
     * Evaluates each selected value provider once against the same input snapshot.
     * @param player render owner
     * @param context shared state and frame locals
     * @param tick frame clock
     * @return context enriched with animation.ID.value, frame, elapsed, position, progress and state
     */
    public Context evaluate(P player, Context context, long tick) {
        if (tracks.isEmpty()) return context;
        var result = context.toBuilder();
        advancing = false;
        tracks.forEach((id, track) -> {
            var sample = resolve(track, player, context, tick);
            advancing |= sample.state() == AnimationPlayback.State.PLAYING;
            var prefix = "animation." + id + ".";
            result.put(prefix + "value", sample.value())
                .put(prefix + "frame", sample.frame()).put(prefix + "elapsed", sample.elapsed())
                .put(prefix + "position", sample.position()).put(prefix + "progress", sample.progress())
                .put(prefix + "state", sample.state().name());
        });
        return result.build();
    }
}
