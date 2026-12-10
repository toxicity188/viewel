package io.github.toxicity188.viewel.animation;

import java.util.List;

/** Finite tick-based sequence. The last frame remains selected after completion. */
public record Timeline<T>(List<T> frames, int ticksPerFrame, int repetitions) {
    public Timeline {
        frames = List.copyOf(frames);
        if (frames.isEmpty() || frames.size() > 1024 || ticksPerFrame < 1 || repetitions < 1)
            throw new IllegalArgumentException("Invalid timeline bounds");
    }
    public T at(long elapsedTicks) {
        if (elapsedTicks < 0) throw new IllegalArgumentException("Negative elapsed ticks");
        long frame = elapsedTicks / ticksPerFrame;
        return frame >= (long) frames.size() * repetitions ? frames.getLast() : frames.get((int)(frame % frames.size()));
    }
    public static double interpolate(double from, double to, double progress, boolean smooth) {
        if (!Double.isFinite(from) || !Double.isFinite(to) || !Double.isFinite(progress))
            throw new IllegalArgumentException("Non-finite interpolation argument");
        double t = Math.clamp(progress, 0, 1);
        if (smooth) t = t * t * (3 - 2 * t);
        return from * (1 - t) + to * t;
    }
}
