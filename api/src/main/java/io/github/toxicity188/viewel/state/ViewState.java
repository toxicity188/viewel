package io.github.toxicity188.viewel.state;

import io.github.toxicity188.lexel.context.Context;
import java.util.*;
import java.util.function.*;

/** Owner-thread state. Snapshots retain value references. Batch edits commit together. */
public final class ViewState {
    private Map<String,Object> values;
    private final Runnable changed;
    private boolean batching;

    public ViewState(Context initial, Runnable changed) {
        values = new HashMap<>(initial.values());
        this.changed = Objects.requireNonNull(changed);
    }

    public <T> Optional<T> get(StateKey<T> key) {
        return Optional.ofNullable(key.type().cast(values.get(key.name())));
    }

    public <T> void set(StateKey<T> key, T value) {
        var previous = get(key);
        var next = key.type().cast(Objects.requireNonNull(value));
        if (previous.filter(next::equals).isPresent()) return;
        values.put(key.name(), next);
        if (!batching) changed.run();
    }

    public void remove(StateKey<?> key) {
        if (get(key).isEmpty()) return;
        values.remove(key.name());
        if (!batching) changed.run();
    }

    public <T> void update(StateKey<T> key, UnaryOperator<T> operation) {
        set(key, operation.apply(get(key).orElseThrow()));
    }

    public void batch(Consumer<ViewState> edit) {
        if (batching) throw new IllegalStateException("Nested state batch");
        var previous = values;
        values = new HashMap<>(values);
        batching = true;
        try { edit.accept(this); }
        catch (RuntimeException | Error ex) { values = previous; throw ex; }
        finally { batching = false; }
        if (!values.equals(previous)) changed.run();
    }

    public Context snapshot() {
        var builder = Context.builder();
        values.forEach(builder::put);
        return builder.build();
    }
}
