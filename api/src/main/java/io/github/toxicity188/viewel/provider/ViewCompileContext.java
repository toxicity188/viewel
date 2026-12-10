package io.github.toxicity188.viewel.provider;

import io.github.toxicity188.lexel.Lexel;
import io.github.toxicity188.itemel.Itemel;
import java.util.Objects;
import io.github.toxicity188.gaml.Gaml;
import io.github.toxicity188.gaml.reflect.TypeToken;
import io.github.toxicity188.gaml.tree.YamlElement;

/** Engines retained by the caller and the registered provider identifier. */
public record ViewCompileContext<P,I>(Lexel<P> lexel, Itemel<P,I> itemel, String providerId) {
    public ViewCompileContext { Objects.requireNonNull(lexel); Objects.requireNonNull(itemel); Objects.requireNonNull(providerId); }

    /**
     * Binds a detached payload to a provider-owned type, preserving generic arguments.
     *
     * @param gaml provider-selected binder
     * @param payload detached payload for this provider
     * @param type expected payload type
     * @param <T> payload type
     * @return bound non-null payload
     * @throws IllegalArgumentException if the payload cannot be bound
     */
    public <T> T bind(Gaml gaml, YamlElement payload, TypeToken<T> type) {
        try {
            return Objects.requireNonNull(gaml.fromYamlTree(payload, type), "Missing provider payload");
        } catch (RuntimeException failure) {
            throw new IllegalArgumentException("Invalid payload for " + providerId, failure);
        }
    }
}
