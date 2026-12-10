package io.github.toxicity188.viewel.session;

import java.util.Objects;
import java.util.Set;

/**
 * Controls logical evaluation. Native transmission always requires a host or player request.
 *
 * @param mode          refresh mode
 * @param watch         immutable set of watched keys, with an empty set matching all keys
 * @param intervalTicks minimum logical evaluation interval in ticks
 * @since 1.0.0
 */
public record RefreshPolicy(
    Mode mode,
    Set<String> watch,
    int intervalTicks
) {
    /**
     * When the engine evaluates invalidations or presents an action result.
     *
     * @since 1.0.0
     */
    public enum Mode {
        /**
         * Requires an explicit evaluation request.
         *
         * @since 1.0.0
         */
        MANUAL,
        /**
         * Queues logical evaluation when watched state changes.
         *
         * @since 1.0.0
         */
        ON_CHANGE,
        /**
         * Requests a refresh after an accepted action when it has not changed the presentation.
         *
         * @since 1.0.0
         */
        ON_ACTION,
        /**
         * Evaluates periodically at the configured interval.
         *
         * @since 1.0.0
         */
        INTERVAL
    }

    /**
     * Change-driven evaluation with a five-tick minimum interval.
     *
     * @since 1.0.0
     */
    public static final RefreshPolicy DEFAULT = new RefreshPolicy(Mode.ON_CHANGE, Set.of(), 5);

    /**
     * Creates a logical refresh policy with an immutable set of watched keys.
     *
     * @param mode          refresh mode
     * @param watch         immutable set of watched keys, with an empty set matching all keys
     * @param intervalTicks minimum logical evaluation interval in ticks
     * @throws IllegalArgumentException if the interval is less than five ticks
     * @since 1.0.0
     */
    public RefreshPolicy {
        Objects.requireNonNull(mode);
        watch = Set.copyOf(watch);
        if (intervalTicks < 5) throw new IllegalArgumentException("Minimum refresh interval is five ticks");
    }
}
