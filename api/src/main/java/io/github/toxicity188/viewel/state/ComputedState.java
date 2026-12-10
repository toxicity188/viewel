package io.github.toxicity188.viewel.state;

import io.github.toxicity188.lexel.context.Context;
import java.util.*;
import java.util.function.Function;

/** Immutable dependency-ordered computation plan. Evaluate on the owner thread. */
public final class ComputedState {
    public record Value<T>(StateKey<T> key, List<String> dependencies, Function<Context,T> compute) {
        public Value {
            Objects.requireNonNull(key);
            dependencies = List.copyOf(dependencies);
            Objects.requireNonNull(compute);
        }
    }
    private final List<Value<?>> order;
    public ComputedState(List<Value<?>> values) {
        var pending = new LinkedHashMap<String,Value<?>>();
        for (var value : values) {
            if (pending.putIfAbsent(value.key.name(), value) != null)
                throw new IllegalArgumentException("Duplicate computed key: " + value.key.name());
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
    public Context evaluate(Context initial) {
        var result = initial;
        for (var value : order) {
            var computed = value.key.type().cast(value.compute.apply(result));
            result = result.toBuilder().put(value.key.name(), computed).build();
        }
        return result;
    }
}
