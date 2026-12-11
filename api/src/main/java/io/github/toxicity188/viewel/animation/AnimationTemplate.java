package io.github.toxicity188.viewel.animation;

import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/**
 * Shared sequence of frame references. A loop repeats the entire finite timeline.
 * @param timeline ordered frames and number of passes in one cycle
 * @param loop whether to repeat cycles indefinitely
 * @param easing easing applied to the normalized cycle progress
 * @param interpolation optional function for blending adjacent frames within a pass
 * @param <T> frame value type, owned by the caller and treated as immutable
 */
public record AnimationTemplate<T>(
    Timeline<T> timeline,
    boolean loop,
    Easing easing,
    @Nullable Interpolation<T> interpolation
) {
    /**
     * Blends two frame values without mutating either input.
     * @param <T> frame value type
     */
    @FunctionalInterface
    public interface Interpolation<T> {
        /**
         * Samples one segment between two keyframes.
         * @param from current frame
         * @param to next frame
         * @param fraction eased segment fraction
         * @return interpolated value
         */
        T between(T from, T to, double fraction);
    }

    /**
     * Creates a discrete frame animation.
     * @param timeline ordered frames
     * @param loop repeat cycles indefinitely
     * @param easing progress curve
     */
    public AnimationTemplate(Timeline<T> timeline, boolean loop, Easing easing) {
        this(timeline, loop, easing, null);
    }

    /** Clamped progress curves. */
    public enum Easing {
        /** Constant rate. */
        LINEAR,
        /** Cubic ease-in and ease-out. */
        SMOOTHSTEP
    }

    /** Validates timing before a template can be shared. */
    public AnimationTemplate {
        Objects.requireNonNull(timeline);
        Objects.requireNonNull(easing);
        Math.multiplyExact((long) timeline.frames().size() * timeline.ticksPerFrame(), timeline.repetitions());
    }

    /**
     * Reads the cycle length including all configured repetitions.
     * @return ticks occupied by one complete cycle
     */
    public long duration() {
        return (long) timeline.frames().size() * timeline.ticksPerFrame() * timeline.repetitions();
    }

    /**
     * Starts an independent instance.
     * @return playback starting at tick zero on a frame-local clock
     */
    public AnimationPlayback<T> playback() {
        return new AnimationPlayback<>(this);
    }
}
