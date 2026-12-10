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
}
