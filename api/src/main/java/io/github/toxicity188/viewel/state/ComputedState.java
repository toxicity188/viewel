/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.state;

import io.github.toxicity188.lexel.context.Context;

import java.util.*;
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

    private final Set<String> dependentKeys;
    private final List<Value<?>> before;
    private final List<Value<?>> after;

    /**
     * Orders computations by their declared dependencies.
     *
     * @param values declarations to snapshot and order
     * @throws IllegalArgumentException if keys repeat, use the reserved animation prefix or form a dependency cycle
     * @since 1.0.0
     */
    public ComputedState(List<Value<?>> values) {
        var pending = new LinkedHashMap<String, Value<?>>();
        for (var value : values) {
            if (value.key.name().startsWith("animation.")) throw new IllegalArgumentException("Reserved computed key: " + value.key.name());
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
        var delayed = new HashSet<String>();
        var early = new ArrayList<Value<?>>();
        var late = new ArrayList<Value<?>>();
        for (var value : sorted) {
            if (value.dependencies.stream().anyMatch(key -> delayed.contains(key) || key.startsWith("animation.") && !key.equals("animation.elapsed"))) {
                delayed.add(value.key.name());
                late.add(value);
            } else {
                early.add(value);
            }
        }
        before = List.copyOf(early);
        after = List.copyOf(late);
        dependentKeys = Set.copyOf(delayed);
    }

    /**
     * Evaluates each declaration once in dependency order.
     *
     * @param initial input context supplied to the first computation
     * @return the context enriched with computed values
     * @since 1.0.0
     */
    public Context evaluate(Context initial) {
        return afterAnimations(beforeAnimations(initial));
    }

    /**
     * Identifies computations evaluated after animations.
     *
     * @return immutable dependency boundary for validating animation sources
     * @since 1.0.0
     */
    public Set<String> animationDependentKeys() {
        return dependentKeys;
    }

    /**
     * Evaluates independent computed values for animation providers.
     *
     * @param initial host-enriched context
     * @return context with animation-independent computations
     * @since 1.0.0
     */
    public Context beforeAnimations(Context initial) {
        return apply(before, initial);
    }

    /**
     * Evaluates computations transitively dependent on sampled animation keys.
     *
     * @param initial sampled animation context
     * @return complete render context
     * @since 1.0.0
     */
    public Context afterAnimations(Context initial) {
        return apply(after, initial);
    }

    private Context apply(List<Value<?>> order, Context initial) {
        var result = initial;
        for (var value : order) {
            var computed = value.key.type().cast(value.compute.apply(result));
            result = result.toBuilder().put(value.key.name(), computed).build();
        }
        return result;
    }

    /**
     * Declares a computation with a snapshot of its dependency names.
     *
     * @param key typed output key
     * @param compute pure calculation on the render context
     * @param dependencies state or animation context names
     * @param <T> output type
     * @return a reusable value declaration
     * @since 1.0.0
     */
    public static <T> Value<T> of(StateKey<T> key, Function<Context, T> compute, String... dependencies) {
        return new Value<>(key, List.of(dependencies), compute);
    }
}
