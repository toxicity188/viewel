package io.github.toxicity188.viewel.animation;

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
}
