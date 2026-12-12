/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.animation;

import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;

/**
 * Shared sequence of frame references. A loop repeats the entire finite timeline.
 *
 * @param timeline ordered frames and number of passes in one cycle
 * @param loop whether to repeat cycles indefinitely
 * @param easing easing applied to the normalized cycle progress
 * @param interpolation optional function for blending adjacent frames within a pass
 * @param tweenTicks total interpolation duration for a two-endpoint tween, zero for keyframes
 * @param autoStart whether a new playback starts running
 * @param scope playback lifetime
 * @param <T> frame value type, owned by the caller and treated as immutable
 * @since 1.0.0
 */
public record AnimationTemplate<T>(
    Timeline<T> timeline,
    boolean loop,
    Easing easing,
    @Nullable Interpolation<T> interpolation,
    long tweenTicks,
    boolean autoStart,
    Scope scope
) {
    /**
     * Blends two frame values without mutating either input.
     *
     * @param <T> frame value type
     * @since 1.0.0
     */
    @FunctionalInterface
    public interface Interpolation<T> {
        /**
         * Samples one segment between two keyframes.
         *
         * @param from current frame
         * @param to next frame
         * @param fraction eased segment fraction
         * @return interpolated value
         * @since 1.0.0
         */
        T between(T from, T to, double fraction);
    }

    /**
     * Creates a discrete frame animation.
     *
     * @param timeline ordered frames
     * @param loop repeat cycles indefinitely
     * @param easing progress curve
     * @since 1.0.0
     */
    public AnimationTemplate(Timeline<T> timeline, boolean loop, Easing easing) {
        this(timeline, loop, easing, null);
    }

    /**
     * Playback lifetime of a declared track.
     *
     * @since 1.0.0
     */
    public enum Scope {
        /**
         * Each frame entry owns fresh playback.
         *
         * @since 1.0.0
         */
        FRAME,
        /**
         * Revisiting the same declaration reuses playback within its owning session.
         *
         * @since 1.0.0
         */
        SESSION
    }

    /**
     * Pure progress curve on the closed unit interval.
     *
     * @since 1.0.0
     */
    @FunctionalInterface
    public interface Easing {
        /**
         * Constant rate.
         *
         * @since 1.0.0
         */
        Easing LINEAR = t -> t;
        /**
         * Cubic ease-in and ease-out.
         *
         * @since 1.0.0
         */
        Easing SMOOTHSTEP = t -> t * t * (3 - 2 * t);

        /**
         * Transforms normalized time. Endpoints must map to themselves.
         *
         * @param fraction normalized time
         * @return finite progress between zero and one
         * @since 1.0.0
         */
        double apply(double fraction);
    }

    /**
     * Creates an automatically playing, frame-local keyframe template.
     *
     * @param timeline shared frame sequence
     * @param loop whether cycles repeat
     * @param easing progress curve
     * @param interpolation optional keyframe interpolation
     * @since 1.0.0
     */
    public AnimationTemplate(Timeline<T> timeline, boolean loop, Easing easing, @Nullable Interpolation<T> interpolation) {
        this(timeline, loop, easing, interpolation, 0, true, Scope.FRAME);
    }

    /**
     * Creates a finite tween reaching its endpoint at exactly duration ticks.
     *
     * @param from initial value
     * @param to final value
     * @param duration positive duration in ticks
     * @param easing progress curve
     * @param interpolation value interpolation
     * @param <T> value type
     * @return immutable tween template
     * @throws IllegalArgumentException if the duration is less than one tick
     * @since 1.0.0
     */
    public static <T> AnimationTemplate<T> tween(T from, T to, long duration, Easing easing, Interpolation<T> interpolation) {
        if (duration < 1) throw new IllegalArgumentException("Tween duration must be positive");
        return new AnimationTemplate<>(new Timeline<>(List.of(from, to), 1, 1), false, easing,
            Objects.requireNonNull(interpolation), duration, true, Scope.FRAME);
    }

    /**
     * Configures initial playback and lifetime.
     *
     * @param automatic whether a new instance advances immediately
     * @param lifetime frame or session
     * @return configured copy
     * @since 1.0.0
     */
    public AnimationTemplate<T> withLifecycle(boolean automatic, Scope lifetime) {
        return new AnimationTemplate<>(timeline, loop, easing, interpolation, tweenTicks, automatic, lifetime);
    }

    /**
     * Validates timing before a template can be shared.
     *
     * @since 1.0.0
     */
    public AnimationTemplate {
        Objects.requireNonNull(timeline);
        Objects.requireNonNull(easing);
        Objects.requireNonNull(scope);
        if (tweenTicks < 0 || tweenTicks > 0 && (timeline.frames().size() != 2 || interpolation == null || loop)) {
            throw new IllegalArgumentException("Invalid tween configuration");
        }
        long passTicks = (long) timeline.frames().size() * timeline.ticksPerFrame();
        if (passTicks > Long.MAX_VALUE / timeline.repetitions()) {
            throw new ArithmeticException("Timeline duration overflows long");
        }
    }

    /**
     * Reads the cycle length including all configured repetitions.
     *
     * @return ticks occupied by one complete cycle
     * @since 1.0.0
     */
    @Contract(pure = true)
    public long duration() {
        if (tweenTicks > 0) return tweenTicks;
        return (long) timeline.frames().size() * timeline.ticksPerFrame() * timeline.repetitions();
    }

    /**
     * Starts an independent instance.
     *
     * @return playback starting at tick zero on a frame-local clock
     * @since 1.0.0
     */
    public AnimationPlayback<T> playback() {
        return new AnimationPlayback<>(this);
    }
}
