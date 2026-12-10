package io.github.toxicity188.viewel.input;

import java.util.Map;
import java.util.Optional;

/**
 * Immutable validated values associated with one submission.
 *
 * @param values declared field IDs and immutable string, boolean or float values
 */
public record InputValues(Map<String,Object> values) {
    /** Empty submission for actions that do not read the form. */
    public static final InputValues EMPTY = new InputValues(Map.of());

    public InputValues {
        values = Map.copyOf(values);
        if (values.values().stream().anyMatch(value -> !(value instanceof String || value instanceof Boolean || value instanceof Float))) {
            throw new IllegalArgumentException("Unsupported input value");
        }
    }

    /**
     * Reads the field using its declared Java type.
     *
     * @param id field ID
     * @param type expected type
     * @param <T> expected value type
     * @return empty if the field was absent
     * @throws ClassCastException if the field has another type
     */
    public <T> Optional<T> get(String id, Class<T> type) {
        return Optional.ofNullable(values.get(id)).map(type::cast);
    }
}