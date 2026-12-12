/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.view;

import io.github.toxicity188.viewel.action.ActionIntent;
import io.github.toxicity188.viewel.action.ViewAction;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.function.Consumer;

/**
 * Detached logical presentation. Buttons receive the session and displayed context.
 *
 * @param title   displayed title
 * @param body    ordered body snapshot
 * @param buttons ordered button snapshot
 * @param inputs  ordered input snapshot
 * @param layout  layout used by the platform renderer
 * @param <P>     player type
 * @param <I>     platform item type
 * @since 1.0.0
 */
public record ViewContent<P, I>(
    Component title,
    List<Body<I>> body,
    List<Button<P>> buttons,
    List<Input> inputs,
    Layout layout
) {
    /**
     * The native dialog kind selected for a rendered view.
     *
     * @since 1.0.0
     */
    public enum Kind {
        /**
         * Selects a notice for zero buttons and a multi-action dialog otherwise.
         *
         * @since 1.0.0
         */
        AUTO,
        /**
         * Displays a notice with at most one button.
         *
         * @since 1.0.0
         */
        NOTICE,
        /**
         * Displays a confirmation with two buttons.
         *
         * @since 1.0.0
         */
        CONFIRMATION,
        /**
         * Displays a grid of one or more buttons.
         *
         * @since 1.0.0
         */
        MULTI_ACTION
    }

    /**
     * Native dialog behavior and button layout.
     *
     * @param kind    selected kind
     * @param columns column count
     * @param escape  whether Escape can close the dialog
     * @param pause   whether the dialog pauses where supported
     * @since 1.0.0
     */
    public record Layout(
        Kind kind,
        int columns,
        boolean escape,
        boolean pause
    ) {
        /**
         * Automatic layout with one column, Escape enabled and pausing disabled.
         *
         * @since 1.0.0
         */
        public static final Layout DEFAULT = new Layout(Kind.AUTO, 1, true, false);

        /**
         * Creates a native dialog layout with a validated column count.
         *
         * @param kind    selected kind
         * @param columns column count
         * @param escape  whether Escape can close the dialog
         * @param pause   whether the dialog pauses where supported
         * @throws IllegalArgumentException if the column count is outside the supported range
         * @since 1.0.0
         */
        public Layout {
            Objects.requireNonNull(kind);
            if (columns < 1 || columns > 32) throw new IllegalArgumentException("Invalid column count");
        }
    }

    /**
     * Creates rendered content with the default native layout.
     *
     * @param title   displayed title
     * @param body    ordered body snapshot
     * @param buttons ordered button snapshot
     * @param inputs  ordered input snapshot
     * @throws IllegalArgumentException if the layout and buttons are incompatible or input IDs are invalid
     * @since 1.0.0
     */
    public ViewContent(Component title, List<Body<I>> body, List<Button<P>> buttons, List<Input> inputs) {
        this(title, body, buttons, inputs, Layout.DEFAULT);
    }

    /**
     * One rendered body entry.
     *
     * @param <I> platform item type
     * @since 1.0.0
     */
    public sealed interface Body<I> permits Text, Item {
    }

    /**
     * An immutable text component in the rendered body.
     *
     * @param component immutable displayed component
     * @param <I>       platform item type
     * @since 1.0.0
     */
    public record Text<I>(
        Component component
    ) implements Body<I> {
        /**
         * Creates a rendered text entry with a non-null component.
         *
         * @param component immutable displayed component
         * @since 1.0.0
         */
        public Text {
            Objects.requireNonNull(component);
        }
    }

    /**
     * An item entry. The producing template controls ownership of its item.
     *
     * @param value platform item returned by the producing template
     * @param <I>   platform item type
     * @since 1.0.0
     */
    public record Item<I>(
        I value
    ) implements Body<I> {
        /**
         * Creates a rendered item entry with a non-null item.
         *
         * @param value platform item returned by the producing template
         * @since 1.0.0
         */
        public Item {
            Objects.requireNonNull(value);
        }
    }

    /**
     * Creates rendered content with no inputs and the default native layout.
     *
     * @param title   displayed title
     * @param body    ordered body snapshot
     * @param buttons ordered button snapshot
     * @throws IllegalArgumentException if the layout and buttons are incompatible or input IDs are invalid
     * @since 1.0.0
     */
    public ViewContent(Component title, List<Body<I>> body, List<Button<P>> buttons) {
        this(title, body, buttons, List.of());
    }

    /**
     * Snapshots rendered body entries, buttons and inputs and checks their layout.
     *
     * @param title   displayed title
     * @param body    ordered body snapshot
     * @param buttons ordered button snapshot
     * @param inputs  ordered input snapshot
     * @param layout  layout used by the platform renderer
     * @throws IllegalArgumentException if the layout and buttons are incompatible or input IDs are invalid
     * @since 1.0.0
     */
    public ViewContent {
        Objects.requireNonNull(title);
        body = List.copyOf(body);
        buttons = List.copyOf(buttons);
        inputs = List.copyOf(inputs);
        Objects.requireNonNull(layout);
        if (layout.kind == Kind.CONFIRMATION && buttons.size() != 2 || layout.kind == Kind.NOTICE && buttons.size() > 1
            || layout.kind == Kind.MULTI_ACTION && buttons.isEmpty()) {
            throw new IllegalArgumentException("Invalid layout button count");
        }
        if (inputs.stream().map(Input::id).distinct().count() != inputs.size()) {
            throw new IllegalArgumentException("Duplicate input id");
        }
        for (var input : inputs) {
            if (!input.id().matches("[a-zA-Z0-9_]+")) throw new IllegalArgumentException("Invalid input id");
            Objects.requireNonNull(input.label());
        }
    }

    /**
     * A rendered input and the validation rules for submitted values.
     *
     * @since 1.0.0
     */
    public sealed interface Input permits TextInput, BooleanInput, ChoiceInput, NumberInput {
        /**
         * Identifies this input within its form.
         *
         * @return the field ID
         * @since 1.0.0
         */
        String id();

        /**
         * Exposes the label rendered for this input.
         *
         * @return the displayed label
         * @since 1.0.0
         */
        Component label();

        /**
         * Checks an untrusted value against this input's type and bounds.
         *
         * @param value raw submitted value, which can be null
         * @return whether the input accepts the value
         * @since 1.0.0
         */
        boolean accepts(Object value);
    }

    /**
     * A rendered boolean toggle.
     *
     * @param id      declaration identifier
     * @param label   displayed label
     * @param initial initial field value or selection
     * @since 1.0.0
     */
    public record BooleanInput(
        String id,
        Component label,
        boolean initial
    ) implements Input {
        /**
         * {@inheritDoc}
         *
         * @since 1.0.0
         */
        public boolean accepts(Object value) {
            return value instanceof Boolean;
        }
    }

    /**
     * A rendered selector with an immutable snapshot of its ordered choices.
     *
     * @param id      declaration identifier
     * @param label   displayed label
     * @param choices ordered option labels by option ID
     * @param initial initial field value or selection
     * @since 1.0.0
     */
    public record ChoiceInput(
        String id,
        Component label,
        Map<String, Component> choices,
        String initial
    ) implements Input {
        /**
         * Creates an ordered selection of labeled options.
         *
         * @param id      declaration identifier
         * @param label   displayed label
         * @param choices ordered option labels by option ID
         * @param initial initial field value or selection
         * @throws IllegalArgumentException if the initial option is unknown
         * @since 1.0.0
         */
        public ChoiceInput {
            if (!choices.containsKey(initial)) throw new IllegalArgumentException("Unknown initial choice");
            choices = Collections.unmodifiableMap(new LinkedHashMap<>(choices));
            choices.forEach((k, v) -> {
                Objects.requireNonNull(k);
                Objects.requireNonNull(v);
            });
        }

        /**
         * {@inheritDoc}
         *
         * @since 1.0.0
         */
        public boolean accepts(Object value) {
            return value instanceof String key && choices.containsKey(key);
        }
    }

    /**
     * A rendered stepped number field. The engine accepts only finite floats on its grid.
     *
     * @param id      declaration identifier
     * @param label   displayed label
     * @param min     minimum finite value
     * @param max     maximum finite value
     * @param step    positive finite increment
     * @param initial initial field value or selection
     * @since 1.0.0
     */
    public record NumberInput(
        String id,
        Component label,
        float min,
        float max,
        float step,
        float initial
    ) implements Input {
        /**
         * Creates a finite stepped numeric input with a valid initial position.
         *
         * @param id      declaration identifier
         * @param label   displayed label
         * @param min     minimum finite value
         * @param max     maximum finite value
         * @param step    positive finite increment
         * @param initial initial field value or selection
         * @throws IllegalArgumentException if range bounds, step or initial value are invalid
         * @since 1.0.0
         */
        public NumberInput {
            if (!Float.isFinite(min) || !Float.isFinite(max) || min >= max || !Float.isFinite(step)
                || step <= 0 || !valid(initial, min, max, step)) {
                throw new IllegalArgumentException("Invalid number range");
            }
        }

        private static boolean valid(float value, float min, float max, float step) {
            if (!Float.isFinite(value) || value < min || value > max) return false;
            double index = ((double) value - min) / step;
            return (float) (min + Math.rint(index) * step) == value;
        }

        /**
         * {@inheritDoc}
         *
         * @since 1.0.0
         */
        public boolean accepts(Object value) {
            return value instanceof Float f && valid(f, min, max, step);
        }
    }

    /**
     * Single-line, required text input. Length is measured in UTF-16 units.
     *
     * @param id        declaration identifier
     * @param label     displayed label
     * @param initial   initial field value or selection
     * @param maxLength maximum UTF-16 length
     * @since 1.0.0
     */
    public record TextInput(
        String id,
        Component label,
        String initial,
        int maxLength
    ) implements Input {
        /**
         * Creates a single-line text input with a bounded initial value.
         *
         * @param id        declaration identifier
         * @param label     displayed label
         * @param initial   initial field value or selection
         * @param maxLength maximum UTF-16 length
         * @throws IllegalArgumentException if the field ID or text length is invalid
         * @since 1.0.0
         */
        public TextInput {
            if (!id.matches("[a-zA-Z0-9_]+")) throw new IllegalArgumentException("Invalid input id");
            Objects.requireNonNull(label);
            if (maxLength < 1 || maxLength > 1024 || initial.length() > maxLength) {
                throw new IllegalArgumentException("Invalid input length");
            }
        }

        /**
         * {@inheritDoc}
         *
         * @since 1.0.0
         */
        public boolean accepts(Object value) {
            return value instanceof String text && !text.isEmpty() && text.length() <= maxLength && text.chars().noneMatch(Character::isISOControl);
        }
    }

    /**
     * Rendered button and its compiled action.
     *
     * @param label   displayed text
     * @param action  owner-thread execution
     * @param tooltip optional hover text
     * @param width   native button width
     * @param intent  input handling for this action
     * @param <P>     player type
     * @since 1.0.0
     */
    public record Button<P>(
        Component label,
        ViewAction<P> action,
        @Nullable Component tooltip,
        int width,
        ActionIntent intent
    ) {
        /**
         * Creates a rendered button with a validated width.
         *
         * @param label   displayed label
         * @param action  action declaration or compiled implementation
         * @param tooltip optional hover text
         * @param width   width in logical pixels
         * @param intent  input validation intent
         * @throws IllegalArgumentException if the width is outside the supported range
         * @since 1.0.0
         */
        public Button {
            Objects.requireNonNull(label);
            Objects.requireNonNull(action);
            Objects.requireNonNull(intent);
            if (width < 1 || width > 1024) throw new IllegalArgumentException("Invalid button width");
        }

        /**
         * Checks whether the button submits the rendered form.
         *
         * @return whether the form is validated before the action runs
         * @since 1.0.0
         */
        public boolean readsInputs() {
            return intent == ActionIntent.SUBMIT;
        }
    }

    /**
     * Copies this presentation with a new title. Body elements, including items, are shared.
     *
     * @param title replacement title
     * @return a shallow copy
     * @since 1.0.0
     */
    public ViewContent<P, I> withTitle(Component title) {
        return new ViewContent<>(title, body, buttons, inputs, layout);
    }

    /**
     * Edits a temporary body list. Elements are shared, so replace mutable items before editing them.
     *
     * @param edit synchronous edit of an independent list
     * @return a shallow copy with a snapshot of the edited list
     * @since 1.0.0
     */
    public ViewContent<P, I> editBody(Consumer<List<Body<I>>> edit) {
        var entries = new ArrayList<>(body);
        edit.accept(entries);
        return new ViewContent<>(title, entries, buttons, inputs, layout);
    }
}
