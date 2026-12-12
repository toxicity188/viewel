/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.animation;

import io.github.toxicity188.lexel.context.Context;
import org.jetbrains.annotations.ApiStatus;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Named playback instances owned by one navigation frame. All methods run on its owner thread.
 *
 * @param <P> render owner type
 * @since 1.0.0
 */
@ApiStatus.Internal
public final class FrameAnimations<P> {
    private record Declaration(
        String id,
        AnimationTrack<?, ?> track
    ) {}

    private record Running<P>(
        AnimationTrack.Instance<P, ?> instance,
        boolean shared,
        long origin
    ) {}

    /**
     * Storage owned by one session and shared by its navigation frames.
     *
     * @param <P> render owner type
     * @since 1.0.0
     */
    public static final class SessionTracks<P> {
        private final Map<Declaration, Running<P>> entries = new LinkedHashMap<>();

        /**
         * Creates an empty store for a new session.
         *
         * @since 1.0.0
         */
        public SessionTracks() {}

        /**
         * Releases all session playback when the session ends.
         *
         * @since 1.0.0
         */
        public void clear() {
            entries.clear();
        }
    }

    private final Map<String, Running<P>> tracks = new LinkedHashMap<>();
    private final boolean followsTargets;
    private boolean advancing;
    private boolean suspended;
    private long elapsed;
    private long resumed;

    /**
     * Creates a detached frame anchored at zero.
     *
     * @param templates compiled declarations
     * @since 1.0.0
     */
    public FrameAnimations(Map<String, ? extends AnimationTrack<P, ?>> templates) {
        this(templates, 0, new SessionTracks<>());
    }

    /**
     * Creates an independent frame.
     *
     * @param templates compiled declarations
     * @param tick session tick at entry
     * @since 1.0.0
     */
    public FrameAnimations(Map<String, ? extends AnimationTrack<P, ?>> templates, long tick) {
        this(templates, tick, new SessionTracks<>());
    }

    /**
     * Opens tracks against a session-owned store.
     *
     * @param templates compiled declarations
     * @param tick session tick at entry
     * @param session owner shared by navigation frames
     * @since 1.0.0
     */
    public FrameAnimations(Map<String, ? extends AnimationTrack<P, ?>> templates, long tick, SessionTracks<P> session) {
        resumed = tick;
        followsTargets = templates.values().stream().anyMatch(AnimationTrack::followsTarget);
        templates.forEach((id, track) -> tracks.put(id, track.scope() == AnimationTemplate.Scope.SESSION
            ? session.entries.computeIfAbsent(new Declaration(id, track), ignored -> new Running<>(track.open(), true, tick))
            : new Running<>(track.open(), false, tick)));
    }

    /**
     * Reports whether a state mutation can retarget a tween.
     *
     * @return true for a frame with reactive destinations
     * @since 1.0.0
     */
    public boolean followsTargets() {
        return followsTargets;
    }

    private long clock(Running<P> track, long tick) {
        return track.shared() ? tick - track.origin() : frameTicks(tick);
    }

    /**
     * Reads the active time accumulated by this frame.
     *
     * @param tick session clock
     * @return frame ticks excluding suspension
     * @since 1.0.0
     */
    public long frameTicks(long tick) {
        return suspended ? elapsed : elapsed + (tick - resumed);
    }

    /**
     * Freezes the frame clock during navigation or external input.
     *
     * @param tick session clock
     * @since 1.0.0
     */
    public void suspend(long tick) {
        elapsed = frameTicks(tick);
        suspended = true;
    }

    /**
     * Continues the frozen frame clock after returning.
     *
     * @param tick session clock
     * @since 1.0.0
     */
    public void resume(long tick) {
        if (!suspended) return;
        resumed = tick;
        suspended = false;
    }

    /**
     * Checks whether clock changes alone warrant another evaluation.
     *
     * @return whether a track was playing at the last sample on the active frame
     * @since 1.0.0
     */
    public boolean advancing() {
        return advancing && !suspended;
    }

    /**
     * Controls a named animation at a frame tick.
     *
     * @param id declared track name
     * @param operation playback command
     * @param tick session clock
     * @param target seek offset
     * @return whether playback timing or state changed
     * @throws IllegalArgumentException if the ID or playback arguments are invalid
     * @since 1.0.0
     */
    public boolean control(String id, AnimationPlayback.Operation operation, long tick, long target) {
        var track = tracks.get(id);
        if (track == null) throw new IllegalArgumentException("Unknown animation: " + id);
        return track.instance().control(operation, clock(track, tick), target);
    }

    /**
     * Samples one track independently of a view render.
     *
     * @param id local animation ID
     * @param player render owner
     * @param context frame state and locals
     * @param tick current session clock
     * @return resolved value and timing, or empty for an unknown track
     * @since 1.0.0
     */
    public Optional<AnimationPlayback.Sample<?>> sample(String id, P player, Context context, long tick) {
        return Optional.ofNullable(tracks.get(id)).map(track -> resolve(track, player, context, tick));
    }

    /**
     * Looks up a checked Java value.
     *
     * @param key typed track identifier
     * @param player owner
     * @param context enriched input snapshot
     * @param tick current session tick
     * @param <T> expected value type
     * @return resolved sample if present
     * @throws ClassCastException if the sampled value is incompatible with the key type
     * @since 1.0.0
     */
    public <T> Optional<AnimationPlayback.Sample<T>> sample(AnimationKey<T> key, P player, Context context, long tick) {
        return sample(key.name(), player, context, tick).map(sample -> sample.map(key.type()::cast));
    }

    private AnimationPlayback.Sample<?> resolve(Running<P> track, P player, Context context, long tick) {
        return track.instance().sample(player, context, clock(track, tick));
    }

    /**
     * Evaluates each selected value provider once against the same input snapshot.
     *
     * @param player render owner
     * @param context shared state and frame locals
     * @param tick session clock
     * @return context enriched with animation.ID.value, frame, elapsed, position, progress and state
     * @since 1.0.0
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
