/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.state;

import io.github.toxicity188.lexel.context.Context;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;

/**
 * Owner-thread state. Snapshots retain value references. Batch edits commit together.
 *
 * @since 1.0.0
 */
public final class ViewState {
    private Map<String, Object> values;
    private final Runnable changed;
    private boolean batching;

    /**
     * Seeds owner-thread state from a shallow copy of an initial context.
     *
     * @param initial initial state values
     * @param changed callback invoked after a committed change
     * @since 1.0.0
     */
    public ViewState(Context initial, Runnable changed) {
        values = new HashMap<>(initial.values());
        this.changed = Objects.requireNonNull(changed);
    }

    /**
     * Reads a typed state entry.
     *
     * @param key entry to read
     * @param <T> expected value type
     * @return the stored value, or empty if absent
     * @throws ClassCastException if the stored value has another type
     * @since 1.0.0
     */
    public <T> Optional<T> get(StateKey<T> key) {
        return Optional.ofNullable(key.type().cast(values.get(key.name())));
    }

    /**
     * Stores a non-null value. Equal values do not trigger change notification.
     *
     * @param key   entry to write
     * @param value value retained by reference
     * @param <T>   value type
     * @throws ClassCastException if an existing value has another type
     * @since 1.0.0
     */
    public <T> void set(StateKey<T> key, T value) {
        var previous = get(key);
        var next = key.type().cast(Objects.requireNonNull(value));
        if (previous.filter(next::equals).isPresent()) return;
        values.put(key.name(), next);
        if (!batching) {
            changed.run();
        }
    }

    /**
     * Removes a state entry if it exists.
     *
     * @param key entry to remove
     * @throws ClassCastException if the stored value has another type
     * @since 1.0.0
     */
    public void remove(StateKey<?> key) {
        if (get(key).isEmpty()) return;
        values.remove(key.name());
        if (!batching) {
            changed.run();
        }
    }

    /**
     * Transforms an existing state value on the owner thread.
     *
     * @param key       entry to update
     * @param operation transformation returning a non-null value
     * @param <T>       value type
     * @throws java.util.NoSuchElementException if the entry is absent
     * @throws ClassCastException               if the stored value has another type
     * @since 1.0.0
     */
    public <T> void update(StateKey<T> key, UnaryOperator<T> operation) {
        set(key, operation.apply(get(key).orElseThrow()));
    }

    /**
     * Applies an edit atomically and notifies once if the resulting values changed. A throwing edit rolls back the state map.
     *
     * @param edit owner-thread edit
     * @throws IllegalStateException if a batch is already active
     * @since 1.0.0
     */
    public void batch(Consumer<ViewState> edit) {
        if (batching) throw new IllegalStateException("Nested state batch");
        var previous = values;
        values = new HashMap<>(values);
        batching = true;
        try {
            edit.accept(this);
        } catch (RuntimeException | Error ex) {
            values = previous;
            throw ex;
        } finally {
            batching = false;
        }
        if (!values.equals(previous)) {
            changed.run();
        }
    }

    /**
     * Captures the current values in a detached context map.
     *
     * @return a shallow snapshot that retains references to the values
     * @since 1.0.0
     */
    public Context snapshot() {
        var builder = Context.builder();
        values.forEach(builder::put);
        return builder.build();
    }
}
