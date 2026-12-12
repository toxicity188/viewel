/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.animation;

import io.github.toxicity188.viewel.state.StateKey;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/**
 * Typed identifier for a named animation value.
 *
 * @param name local declaration name containing letters, digits, underscores or hyphens
 * @param type expected reference type of the sampled value
 * @param <T> value type
 * @since 1.0.0
 */
public record AnimationKey<T>(
    @NotNull String name,
    @NotNull Class<T> type
) {
    /**
     * Creates a key for a checked animation lookup.
     *
     * @param name local declaration name
     * @param type expected reference type
     * @throws IllegalArgumentException if the name is invalid or the type is primitive
     * @since 1.0.0
     */
    public AnimationKey {
        if (!name.matches("[a-zA-Z0-9_-]+")) throw new IllegalArgumentException("Invalid animation name: " + name);
        if (Objects.requireNonNull(type).isPrimitive()) throw new IllegalArgumentException("Expected a reference animation type: " + type);
    }

    /**
     * Creates a typed key.
     *
     * @param name entry name
     * @param type runtime value type
     * @param <T> value type
     * @return the validated key
     * @throws IllegalArgumentException if the name is invalid or the type is primitive
     * @since 1.0.0
     */
    public static <T> AnimationKey<T> of(String name, Class<T> type) {
        return new AnimationKey<>(name, type);
    }

    /**
     * Creates a {@link Double} key.
     *
     * @param name entry name
     * @return the validated key
     * @throws IllegalArgumentException if the name is invalid
     * @since 1.0.0
     */
    public static AnimationKey<Double> decimal(String name) {
        return of(name, Double.class);
    }

    /**
     * Identifies the sampled value in the render context.
     *
     * @return the typed animation dependency
     * @since 1.0.0
     */
    public StateKey<T> valueKey() {
        return StateKey.of("animation." + name + ".value", type);
    }
}
