package io.github.toxicity188.viewel.animation;

import java.util.Objects;

/**
 * Typed identifier for a named non-null animation value.
 * @param name local declaration name
 * @param type expected value class
 * @param <T> value type
 */
public record AnimationKey<T>(String name, Class<T> type) {
    /** Checks the identifier and value class. */
    public AnimationKey {
        if (!name.matches("[a-zA-Z0-9_-]+")) throw new IllegalArgumentException("Invalid animation name: " + name);
        Objects.requireNonNull(type);
    }
}
