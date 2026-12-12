/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.animation;

import java.util.List;

/**
 * Finite tick-based sequence. The last frame remains selected after completion.
 *
 * @param frames        ordered frames copied into an immutable list
 * @param ticksPerFrame positive duration of each frame in owner ticks
 * @param repetitions   number of complete passes through the frames
 * @param <T>           value type
 * @since 1.0.0
 */
public record Timeline<T>(
    List<T> frames,
    int ticksPerFrame,
    int repetitions
) {
    /**
     * Creates a bounded sequence of immutable frame references.
     *
     * @param frames        ordered frames copied into an immutable list
     * @param ticksPerFrame positive duration of each frame in owner ticks
     * @param repetitions   number of complete passes through the frames
     * @throws IllegalArgumentException if frame count, duration or repetitions are outside the supported bounds
     * @since 1.0.0
     */
    public Timeline {
        frames = List.copyOf(frames);
        if (frames.isEmpty() || frames.size() > 1024 || ticksPerFrame < 1 || repetitions < 1) {
            throw new IllegalArgumentException("Invalid timeline bounds");
        }
    }

    /**
     * Selects a frame at a nonnegative tick offset.
     *
     * @param elapsedTicks owner ticks since the timeline started
     * @return the selected frame, holding the last frame after completion
     * @throws IllegalArgumentException if the offset is negative
     * @since 1.0.0
     */
    public T at(long elapsedTicks) {
        return frames.get(indexAt(elapsedTicks));
    }

    /**
     * Selects the index used by {@link #at(long)}.
     *
     * @param elapsedTicks nonnegative tick offset
     * @return zero-based selected frame, holding the final frame after completion
     * @since 1.0.0
     */
    public int indexAt(long elapsedTicks) {
        if (elapsedTicks < 0) throw new IllegalArgumentException("Negative elapsed ticks");
        long frame = elapsedTicks / ticksPerFrame;
        return frame >= (long) frames.size() * repetitions ? frames.size() - 1 : (int) (frame % frames.size());
    }

    /**
     * Interpolates between two finite endpoints with clamped progress.
     *
     * @param from     start value
     * @param to       end value
     * @param progress progress, clamped to the range from zero to one
     * @param smooth   whether to apply smoothstep easing
     * @return the interpolated value
     * @throws IllegalArgumentException if an argument is non-finite
     * @since 1.0.0
     */
    public static double interpolate(double from, double to, double progress, boolean smooth) {
        if (!Double.isFinite(from) || !Double.isFinite(to) || !Double.isFinite(progress)) {
            throw new IllegalArgumentException("Non-finite interpolation argument");
        }
        double t = Math.clamp(progress, 0, 1);
        if (smooth) {
            t = t * t * (3 - 2 * t);
        }
        return from * (1 - t) + to * t;
    }
}
