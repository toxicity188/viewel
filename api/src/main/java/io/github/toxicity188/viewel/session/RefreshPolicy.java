/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.session;

import java.util.Objects;
import java.util.Set;

/**
 * Controls logical evaluation and automatic presentation.
 *
 * @param mode          refresh mode
 * @param watch         immutable set of watched keys, with an empty set matching all keys
 * @param intervalTicks minimum logical evaluation interval in ticks
 * @param safety        permission for automatic presentation
 * @since 1.0.0
 */
public record RefreshPolicy(
    Mode mode,
    Set<String> watch,
    int intervalTicks,
    RefreshSafety safety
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
     * Preserves the default ownership requirement.
     *
     * @param mode          refresh mode
     * @param watch         immutable set of watched keys, with an empty set matching all keys
     * @param intervalTicks minimum logical evaluation interval in ticks
     * @throws IllegalArgumentException if the interval is less than five ticks
     * @since 1.0.0
     */
    public RefreshPolicy(Mode mode, Set<String> watch, int intervalTicks) {
        this(mode, watch, intervalTicks, RefreshSafety.OWNED_ONLY);
    }

    /**
     * Copies the watched keys and validates the evaluation interval.
     *
     * @param mode          refresh mode
     * @param watch         keys to watch, with an empty set matching all keys
     * @param intervalTicks minimum logical evaluation interval in ticks
     * @param safety        permission for automatic presentation
     * @throws IllegalArgumentException if the interval is less than five ticks
     * @since 1.0.0
     */
    public RefreshPolicy {
        Objects.requireNonNull(mode);
        Objects.requireNonNull(safety);
        watch = Set.copyOf(watch);
        if (intervalTicks < 5) throw new IllegalArgumentException("Minimum refresh interval is five ticks");
    }
}
