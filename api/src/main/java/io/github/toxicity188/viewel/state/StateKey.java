/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.state;

import java.util.Objects;

/**
 * Names a non-null typed value in one state scope.
 *
 * @param type runtime class used to check stored values
 * @param <T>  value type
 * @param name context entry name
 * @since 1.0.0
 */
public record StateKey<T>(
    String name,
    Class<T> type
) {
    /**
     * Creates a typed key for the given state name.
     *
     * @param type runtime class used to check stored values
     * @param name context entry name
     * @since 1.0.0
     */
    public StateKey {
        if (name.isBlank()) throw new IllegalArgumentException("Blank state key");
        Objects.requireNonNull(type);
    }

    /**
     * Creates a typed key.
     *
     * @param name entry name
     * @param type runtime value type
     * @param <T> value type
     * @return the validated key
     * @throws IllegalArgumentException if the name is blank
     * @since 1.0.0
     */
    public static <T> StateKey<T> of(String name, Class<T> type) {
        return new StateKey<>(name, type);
    }

    /**
     * Creates a {@link Integer} key.
     *
     * @param name entry name
     * @return the validated key
     * @throws IllegalArgumentException if the name is blank
     * @since 1.0.0
     */
    public static StateKey<Integer> integer(String name) {
        return of(name, Integer.class);
    }

    /**
     * Creates a {@link Double} key.
     *
     * @param name entry name
     * @return the validated key
     * @throws IllegalArgumentException if the name is blank
     * @since 1.0.0
     */
    public static StateKey<Double> decimal(String name) {
        return of(name, Double.class);
    }

    /**
     * Creates a {@link String} key.
     *
     * @param name entry name
     * @return the validated key
     * @throws IllegalArgumentException if the name is blank
     * @since 1.0.0
     */
    public static StateKey<String> string(String name) {
        return of(name, String.class);
    }

    /**
     * Creates a {@link Boolean} key.
     *
     * @param name entry name
     * @return the validated key
     * @throws IllegalArgumentException if the name is blank
     * @since 1.0.0
     */
    public static StateKey<Boolean> flag(String name) {
        return of(name, Boolean.class);
    }
}
