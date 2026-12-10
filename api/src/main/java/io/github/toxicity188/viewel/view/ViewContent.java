package io.github.toxicity188.viewel.view;

import net.kyori.adventure.text.Component;
import io.github.toxicity188.viewel.action.ActionIntent;
import io.github.toxicity188.viewel.action.ViewAction;
import org.jetbrains.annotations.Nullable;
import java.util.*;


/** Detached logical presentation. Buttons receive the session and displayed context. */
public record ViewContent<P,I>(Component title, List<Body<I>> body, List<Button<P>> buttons, List<Input> inputs, Layout layout) {
    public enum Kind { AUTO, NOTICE, CONFIRMATION, MULTI_ACTION }
    public record Layout(Kind kind, int columns, boolean escape, boolean pause) {
        public static final Layout DEFAULT = new Layout(Kind.AUTO,1,true,false);
        public Layout {
            Objects.requireNonNull(kind);
            if (columns < 1 || columns > 32) throw new IllegalArgumentException("Invalid column count");
        }
    }
    public ViewContent(Component title, List<Body<I>> body, List<Button<P>> buttons, List<Input> inputs) {
        this(title,body,buttons,inputs,Layout.DEFAULT);
    }
    public sealed interface Body<I> permits Text, Item {}
    public record Text<I>(Component component) implements Body<I> { public Text { Objects.requireNonNull(component); } }
    public record Item<I>(I value) implements Body<I> { public Item { Objects.requireNonNull(value); } }
    public ViewContent(Component title, List<Body<I>> body, List<Button<P>> buttons) {
        this(title, body, buttons, List.of());
    }
    public ViewContent {
        Objects.requireNonNull(title);
        body = List.copyOf(body);
        buttons = List.copyOf(buttons);
        inputs = List.copyOf(inputs);
        Objects.requireNonNull(layout);
        if (layout.kind == Kind.CONFIRMATION && buttons.size() != 2 || layout.kind == Kind.NOTICE && buttons.size() > 1
                || layout.kind == Kind.MULTI_ACTION && buttons.isEmpty()) throw new IllegalArgumentException("Invalid layout button count");
        if (inputs.stream().map(Input::id).distinct().count() != inputs.size())
            throw new IllegalArgumentException("Duplicate input id");
        for (var input : inputs) {
            if (!input.id().matches("[a-zA-Z0-9_]+")) throw new IllegalArgumentException("Invalid input id");
            Objects.requireNonNull(input.label());
        }
    }
    public sealed interface Input permits TextInput, BooleanInput, ChoiceInput, NumberInput {
        String id();
        Component label();
        boolean accepts(Object value);
    }
    public record BooleanInput(String id, Component label, boolean initial) implements Input {
        public boolean accepts(Object value) { return value instanceof Boolean; }
    }
    public record ChoiceInput(String id, Component label, Map<String,Component> choices, String initial) implements Input {
        public ChoiceInput {
            if (!choices.containsKey(initial)) throw new IllegalArgumentException("Unknown initial choice");
            choices = Collections.unmodifiableMap(new LinkedHashMap<>(choices));
            choices.forEach((k,v) -> { Objects.requireNonNull(k); Objects.requireNonNull(v); });
        }
        public boolean accepts(Object value) { return value instanceof String key && choices.containsKey(key); }
    }
    public record NumberInput(String id, Component label, float min, float max, float step, float initial) implements Input {
        public NumberInput {
            if (!Float.isFinite(min) || !Float.isFinite(max) || min >= max || !Float.isFinite(step)
                    || step <= 0 || !valid(initial,min,max,step)) throw new IllegalArgumentException("Invalid number range");
        }
        private static boolean valid(float value, float min, float max, float step) {
            if (!Float.isFinite(value) || value < min || value > max) return false;
            double index = ((double)value - min) / step;
            return (float)(min + Math.rint(index) * step) == value;
        }
        public boolean accepts(Object value) { return value instanceof Float f && valid(f,min,max,step); }
    }

    /** Single-line, required text input. Length is measured in UTF-16 units. */
    public record TextInput(String id, Component label, String initial, int maxLength) implements Input {
        public TextInput {
            if (!id.matches("[a-zA-Z0-9_]+")) throw new IllegalArgumentException("Invalid input id");
            Objects.requireNonNull(label);
            if (maxLength < 1 || maxLength > 1024 || initial.length() > maxLength)
                throw new IllegalArgumentException("Invalid input length");
        }
        public boolean accepts(Object value) {
            return value instanceof String text && !text.isEmpty() && text.length() <= maxLength && text.chars().noneMatch(Character::isISOControl);
        }
    }

    /**
     * Rendered button and its compiled action.
     *
     * @param label displayed text
     * @param action owner-thread execution
     * @param tooltip optional hover text
     * @param width native button width
     * @param intent input handling for this action
     * @param <P> player type
     */
    public record Button<P>(Component label, ViewAction<P> action, @Nullable Component tooltip, int width, ActionIntent intent) {
        public Button {
            Objects.requireNonNull(label);
            Objects.requireNonNull(action);
            Objects.requireNonNull(intent);
            if (width < 1 || width > 1024) throw new IllegalArgumentException("Invalid button width");
        }

        /** @return whether the form is validated before the action runs */
        public boolean readsInputs() {
            return intent == ActionIntent.SUBMIT;
        }
    }
}