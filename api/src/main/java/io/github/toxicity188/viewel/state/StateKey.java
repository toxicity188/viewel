package io.github.toxicity188.viewel.state;

import java.util.Objects;

/** Names a non-null typed value in one state scope. */
public record StateKey<T>(String name, Class<T> type) {
    public StateKey {
        if (name.isBlank()) throw new IllegalArgumentException("Blank state key");
        Objects.requireNonNull(type);
    }
}
