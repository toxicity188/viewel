/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.animation;

import java.util.Objects;
import java.util.function.Function;

/**
 * Owner-thread playback on a caller-supplied, nondecreasing frame clock. No tasks or platform references.
 *
 * @param <T> shared frame value type
 * @since 1.0.0
 */
public final class AnimationPlayback<T> {
    /**
     * Observable lifecycle. Completion and explicit stop both hold the last frame.
     *
     * @since 1.0.0
     */
    public enum State {
        /**
         * Advances with the frame clock.
         *
         * @since 1.0.0
         */
        PLAYING,
        /**
         * Holds the current position.
         *
         * @since 1.0.0
         */
        PAUSED,
        /**
         * Reached the finite timeline end.
         *
         * @since 1.0.0
         */
        COMPLETED,
        /**
         * Explicitly held at the final frame.
         *
         * @since 1.0.0
         */
        STOPPED
    }

    /**
     * Controls applied at a frame tick. Start is idempotent during playback.
     *
     * @since 1.0.0
     */
    public enum Operation {
        /**
         * Starts or resumes playback.
         *
         * @since 1.0.0
         */
        START,
        /**
         * Freezes a playing animation.
         *
         * @since 1.0.0
         */
        PAUSE,
        /**
         * Continues a paused animation.
         *
         * @since 1.0.0
         */
        RESUME,
        /**
         * Pauses playback or starts it again.
         *
         * @since 1.0.0
         */
        TOGGLE,
        /**
         * Replays from the first frame.
         *
         * @since 1.0.0
         */
        RESTART,
        /**
         * Holds the final frame until another command.
         *
         * @since 1.0.0
         */
        STOP,
        /**
         * Moves to an absolute elapsed time.
         *
         * @since 1.0.0
         */
        SEEK
    }

    /**
     * One coherent clock sample.
     *
     * @param value selected frame value
     * @param frame zero-based frame index
     * @param elapsed total played ticks excluding pauses
     * @param position tick within the current cycle, or duration at its end
     * @param progress eased cycle progress from zero through one
     * @param state playback lifecycle
     * @param <T> frame value type
     * @since 1.0.0
     */
    public record Sample<T>(
        T value,
        int frame,
        long elapsed,
        long position,
        double progress,
        State state
    ) {
        /**
         * Maps the sampled value and retains timing.
         *
         * @param mapper value conversion
         * @param <U> result type
         * @return converted sample
         * @since 1.0.0
         */
        public <U> Sample<U> map(Function<? super T, U> mapper) {
            return new Sample<>(mapper.apply(value), frame, elapsed, position, progress, state);
        }
    }

    private AnimationTemplate<T> template;
    private State state = State.PLAYING;
    private long offset;
    private long anchor;

    AnimationPlayback(AnimationTemplate<T> template) {
        this.template = template;
        if (!template.autoStart()) {
            state = State.PAUSED;
        }
    }

    /**
     * Evaluates timing without changing playback or scheduling work.
     *
     * @param tick nonnegative current frame clock
     * @return a snapshot for this tick
     * @throws IllegalArgumentException if the clock is before the last control or the easing returns invalid progress
     * @since 1.0.0
     */
    public Sample<T> sample(long tick) {
        if (tick < anchor) throw new IllegalArgumentException("Frame clock moved backwards");
        long elapsed = offset;
        if (state == State.PLAYING) {
            long delta = tick - anchor;
            elapsed += Math.min(delta, Long.MAX_VALUE - offset);
        }
        long duration = template.duration();
        var effective = state;
        if (!template.loop() && elapsed >= duration && state != State.STOPPED) {
            effective = State.COMPLETED;
            elapsed = duration;
        }
        long position = template.loop() && effective != State.STOPPED ? elapsed % duration : elapsed;
        var timeline = template.timeline();
        if (template.tweenTicks() > 0) {
            double t = ease((double) position / duration);
            var value = Objects.requireNonNull(template.interpolation())
                .between(timeline.frames().getFirst(), timeline.frames().getLast(), t);
            return new Sample<>(value, position == duration ? 1 : 0, elapsed, position, t, effective);
        }
        int frame = timeline.indexAt(position);
        double fraction = position >= duration ? 1 : (double) position / Math.max(1, duration - 1);
        double progress = ease(fraction);
        var value = timeline.frames().get(frame);
        var interpolation = template.interpolation();
        if (interpolation != null && frame + 1 < timeline.frames().size()) {
            double segment = (double) (position % timeline.ticksPerFrame()) / timeline.ticksPerFrame();
            double eased = ease(segment);
            value = interpolation.between(value, timeline.frames().get(frame + 1), eased);
        }
        return new Sample<>(value, frame, elapsed, position, progress, effective);
    }

    private double ease(double fraction) {
        if (fraction == 0 || fraction == 1) return fraction;
        double value = template.easing().apply(fraction);
        if (!(value >= 0 && value <= 1)) throw new IllegalArgumentException("Invalid easing result");
        return value;
    }

    /**
     * Changes a tween destination, continuing from its current value. A paused tween remains paused.
     * Explicitly stopped playback holds the new endpoint until restarted.
     *
     * @param target new destination
     * @param tick current clock
     * @return whether the destination changed
     * @throws IllegalStateException if this playback is a keyframe track
     * @since 1.0.0
     */
    public boolean retarget(T target, long tick) {
        if (template.tweenTicks() == 0) throw new IllegalStateException("Retarget requires a tween");
        if (template.timeline().frames().getLast().equals(target)) return false;
        var current = sample(tick);
        template = AnimationTemplate.tween(current.value(), target, template.duration(), template.easing(), template.interpolation());
        offset = current.state() == State.STOPPED ? template.duration() : 0;
        anchor = tick;
        state = switch (current.state()) {
            case STOPPED -> State.STOPPED;
            case PAUSED -> State.PAUSED;
            default -> State.PLAYING;
        };
        return true;
    }

    /**
     * Changes playback at an owner tick. Restart begins a new cycle. Seek preserves pause and
     * resumes a terminal playback at its new position. A finite seek clamps to the end.
     *
     * @param operation requested transition
     * @param tick current frame clock
     * @param target nonnegative absolute elapsed ticks for seek, ignored by other operations
     * @return whether playback timing or state changed
     * @throws IllegalArgumentException if the clock, easing or seek offset is invalid
     * @since 1.0.0
     */
    public boolean control(Operation operation, long tick, long target) {
        var current = sample(tick);
        long elapsed = current.elapsed();
        var next = current.state();
        switch (operation) {
            case START -> {
                if (next == State.PLAYING) return false;
                if (next != State.PAUSED) {
                    elapsed = 0;
                }
                next = State.PLAYING;
            }
            case RESTART -> {
                elapsed = 0;
                next = State.PLAYING;
            }
            case STOP -> {
                elapsed = template.duration();
                next = State.STOPPED;
            }
            case SEEK -> {
                if (target < 0) throw new IllegalArgumentException("Negative seek");
                elapsed = template.loop() ? target : Math.min(target, template.duration());
                if (!template.loop() && elapsed == template.duration()) {
                    next = State.COMPLETED;
                } else if (next != State.PAUSED) {
                    next = State.PLAYING;
                }
            }
            case PAUSE -> {
                if (next != State.PLAYING) return false;
                next = State.PAUSED;
            }
            case RESUME -> {
                if (next != State.PAUSED) return false;
                next = State.PLAYING;
            }
            case TOGGLE -> {
                if (next == State.STOPPED || next == State.COMPLETED) {
                    elapsed = 0;
                }
                next = next == State.PLAYING ? State.PAUSED : State.PLAYING;
            }
        }
        if (elapsed == current.elapsed() && next == current.state()) return false;
        anchor = tick;
        offset = elapsed;
        state = next;
        return true;
    }
}
