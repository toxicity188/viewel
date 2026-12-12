/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.input;

import org.jetbrains.annotations.Unmodifiable;

import java.util.Map;
import java.util.Optional;

/**
 * Immutable validated values associated with one submission.
 *
 * @param values declared field IDs and immutable string, boolean or float values
 * @since 1.0.0
 */
public record InputValues(
    Map<String, Object> values
) {
    /**
     * Empty submission for actions that do not read the form.
     *
     * @since 1.0.0
     */
    public static final InputValues EMPTY = new InputValues(Map.of());

    /**
     * Snapshots the validated values of one submission.
     *
     * @param values field IDs and immutable values accepted by the input API
     * @throws IllegalArgumentException if a value has an unsupported input type
     * @since 1.0.0
     */
    public InputValues {
        values = Map.copyOf(values);
        if (values.values().stream().anyMatch(value -> !(value instanceof String || value instanceof Boolean || value instanceof Float))) {
            throw new IllegalArgumentException("Unsupported input value");
        }
    }

    /**
     * Returns the validated fields of this submission.
     *
     * @return an unmodifiable snapshot keyed by field ID
     * @since 1.0.0
     */
    @Override
    public @Unmodifiable Map<String, Object> values() {
        return values;
    }

    /**
     * Reads the field using its declared Java type.
     *
     * @param id   field ID
     * @param type expected type
     * @param <T>  expected value type
     * @return the typed field value, or empty if the field was absent
     * @throws ClassCastException if the field has another type
     * @since 1.0.0
     */
    public <T> Optional<T> get(String id, Class<T> type) {
        return Optional.ofNullable(values.get(id)).map(type::cast);
    }
}
