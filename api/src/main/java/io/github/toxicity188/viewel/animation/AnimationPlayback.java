package io.github.toxicity188.viewel.animation;

/**
 * Owner-thread playback on a caller-supplied, nondecreasing frame clock. No tasks or platform references.
 * @param <T> shared frame value type
 */
public final class AnimationPlayback<T> {
    /** Observable lifecycle. Completion and explicit stop both hold the last frame. */
    public enum State {
        /** Advances with the frame clock. */
        PLAYING,
        /** Holds the current position. */
        PAUSED,
        /** Reached the finite timeline end. */
        COMPLETED,
        /** Explicitly held at the final frame. */
        STOPPED
    }

    /** Controls applied at a frame tick. Start is idempotent during playback. */
    public enum Operation {
        /** Starts or resumes playback. */
        START,
        /** Freezes a playing animation. */
        PAUSE,
        /** Continues a paused animation. */
        RESUME,
        /** Pauses playback or starts it again. */
        TOGGLE,
        /** Replays from the first frame. */
        RESTART,
        /** Holds the final frame until another command. */
        STOP,
        /** Moves to an absolute elapsed time. */
        SEEK
    }

    /**
     * One coherent clock sample.
     * @param value selected frame value
     * @param frame zero-based frame index
     * @param elapsed total played ticks excluding pauses
     * @param position tick within the current cycle, or duration at its end
     * @param progress eased cycle progress from zero through one
     * @param state playback lifecycle
     * @param <T> frame value type
     */
    public record Sample<T>(T value, int frame, long elapsed, long position, double progress, State state) {}

    private final AnimationTemplate<T> template;
    private State state = State.PLAYING;
    private long offset;
    private long anchor;

    AnimationPlayback(AnimationTemplate<T> template) {
        this.template = template;
    }

    /**
     * Evaluates timing without changing playback or scheduling work.
     * @param tick nonnegative current frame clock
     * @return a snapshot for this tick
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
        int frame = timeline.indexAt(position);
        double fraction = position >= duration ? 1 : (double) position / Math.max(1, duration - 1);
        double progress = Timeline.interpolate(0, 1, fraction, template.easing() == AnimationTemplate.Easing.SMOOTHSTEP);
        var value = timeline.frames().get(frame);
        var interpolation = template.interpolation();
        if (interpolation != null && frame + 1 < timeline.frames().size()) {
            double segment = (double) (position % timeline.ticksPerFrame()) / timeline.ticksPerFrame();
            double eased = Timeline.interpolate(0, 1, segment, template.easing() == AnimationTemplate.Easing.SMOOTHSTEP);
            value = interpolation.between(value, timeline.frames().get(frame + 1), eased);
        }
        return new Sample<>(value, frame, elapsed, position, progress, effective);
    }

    /**
     * Changes playback at an owner tick. Restart begins a new cycle. Seek preserves pause and
     * resumes a terminal playback at its new position. A finite seek clamps to the end.
     * @param operation requested transition
     * @param tick current frame clock
     * @param target nonnegative absolute elapsed ticks for seek, ignored by other operations
     * @return whether playback timing or state changed
     */
    public boolean control(Operation operation, long tick, long target) {
        var current = sample(tick);
        long elapsed = current.elapsed();
        var next = current.state();
        switch (operation) {
            case START -> {
                if (next == State.PLAYING) return false;
                if (next != State.PAUSED) elapsed = 0;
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
                if (next != State.PAUSED) next = State.PLAYING;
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
                if (next == State.STOPPED || next == State.COMPLETED) elapsed = 0;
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
