package io.github.toxicity188.viewel.provider;

import io.github.toxicity188.gaml.Gaml;
import io.github.toxicity188.gaml.reflect.TypeToken;
import io.github.toxicity188.gaml.tree.YamlElement;
import io.github.toxicity188.itemel.Itemel;
import io.github.toxicity188.lexel.Lexel;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/**
 * Engines retained by the caller and the registered provider identifier.
 *
 * @param lexel      caller-owned text engine
 * @param itemel     caller-owned item engine sharing the text engine
 * @param providerId registered extension ID
 * @param <P>        player type
 * @param <I>        platform item type
 * @since 1.0.0
 */
public record ViewCompileContext<P, I>(
    Lexel<P> lexel,
    Itemel<P, I> itemel,
    String providerId
) {
    /**
     * Captures the existing host engines and provider identifier.
     *
     * @param lexel      caller-owned text engine
     * @param itemel     caller-owned item engine sharing the text engine
     * @param providerId registered extension ID
     * @since 1.0.0
     */
    public ViewCompileContext {
        Objects.requireNonNull(lexel);
        Objects.requireNonNull(itemel);
        Objects.requireNonNull(providerId);
    }

    /**
     * Binds a detached payload to a provider-owned type, preserving generic arguments.
     *
     * @param gaml    provider-selected binder
     * @param payload detached payload for this provider, or null if omitted
     * @param type    expected payload type
     * @param <T>     payload type
     * @return bound non-null payload
     * @throws IllegalArgumentException if the payload is missing or cannot be bound
     * @since 1.0.0
     */
    public <T> T bind(Gaml gaml, @Nullable YamlElement payload, TypeToken<T> type) {
        try {
            var node = Objects.requireNonNull(payload, "Missing provider payload");
            return Objects.requireNonNull(gaml.fromYamlTree(node, type), "Missing provider payload");
        } catch (RuntimeException failure) {
            throw new IllegalArgumentException("Invalid payload for " + providerId, failure);
        }
    }
}
