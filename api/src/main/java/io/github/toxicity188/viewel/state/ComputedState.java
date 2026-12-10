package io.github.toxicity188.viewel.state;

import io.github.toxicity188.lexel.context.Context;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/**
 * Immutable dependency-ordered computation plan. Evaluate on the owner thread.
 *
 * @since 1.0.0
 */
public final class ComputedState {
    /**
     * Declares one computed value and its dependencies.
     *
     * @param key          typed key populated in the render context
     * @param dependencies context keys read by the computation
     * @param compute      owner-thread computation of the declared value
     * @param <T>          value type
     * @since 1.0.0
     */
    public record Value<T>(
        StateKey<T> key,
        List<String> dependencies,
        Function<Context, T> compute
    ) {
        /**
         * Creates a computed state declaration with an immutable dependency list.
         *
         * @param key          typed key populated in the render context
         * @param dependencies context keys read by the computation
         * @param compute      owner-thread computation of the declared value
         * @since 1.0.0
         */
        public Value {
            Objects.requireNonNull(key);
            dependencies = List.copyOf(dependencies);
            Objects.requireNonNull(compute);
        }
    }

    private final List<Value<?>> order;

    /**
     * Orders computations by their declared dependencies.
     *
     * @param values declarations to snapshot and order
     * @throws IllegalArgumentException if keys repeat or dependencies form a cycle
     * @since 1.0.0
     */
    public ComputedState(List<Value<?>> values) {
        var pending = new LinkedHashMap<String, Value<?>>();
        for (var value : values) {
            if (pending.putIfAbsent(value.key.name(), value) != null) {
                throw new IllegalArgumentException("Duplicate computed key: " + value.key.name());
            }
        }
        var sorted = new ArrayList<Value<?>>();
        while (!pending.isEmpty()) {
            var next = pending.values().stream()
                .filter(v -> v.dependencies.stream().noneMatch(pending::containsKey)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Computed dependency cycle: " + pending.keySet()));
            pending.remove(next.key.name());
            sorted.add(next);
        }
        order = List.copyOf(sorted);
    }

    /**
     * Evaluates each declaration once in dependency order.
     *
     * @param initial input context supplied to the first computation
     * @return the context enriched with computed values
     * @since 1.0.0
     */
    public Context evaluate(Context initial) {
        var result = initial;
        for (var value : order) {
            var computed = value.key.type().cast(value.compute.apply(result));
            result = result.toBuilder().put(value.key.name(), computed).build();
        }
        return result;
    }
}
