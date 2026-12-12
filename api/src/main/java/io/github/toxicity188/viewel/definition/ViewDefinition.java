/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.definition;

import io.github.toxicity188.gaml.annotation.SerializedName;
import io.github.toxicity188.gaml.annotation.YamlNullable;
import io.github.toxicity188.gaml.tree.YamlElement;
import io.github.toxicity188.gaml.tree.YamlMapping;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/**
 * Version-one view declaration. Collections are ordered snapshots, and extension payloads are detached.
 *
 * @param title           title text provider
 * @param body            ordered source body entries, or null for none
 * @param buttons         ordered source button entries, or null for none
 * @param inputs          ordered source input entries, or null for none
 * @param layout          native dialog layout, or null for the default
 * @param options         native Escape and pause options, or null for defaults
 * @param refresh         refresh policy, or null for the default
 * @param renderer        registered renderer ID, or null for native
 * @param canvas          Canvas declaration, or null for other renderers
 * @param theme           Canvas theme override, or null for the default
 * @param rendererOptions renderer-owned payload, or null
 * @since 1.0.0
 */
public record ViewDefinition(
    Provider title,
    @YamlNullable List<Body> body,
    @YamlNullable List<Button> buttons,
    @YamlNullable List<Input> inputs,
    @YamlNullable @Nullable Layout layout,
    @YamlNullable @Nullable Options options,
    @YamlNullable @Nullable Refresh refresh,
    @YamlNullable @Nullable String renderer,
    @YamlNullable @Nullable CanvasDefinition canvas,
    @YamlNullable @Nullable String theme,
    @SerializedName("renderer-options") @YamlNullable @Nullable YamlElement rendererOptions
) {
    /**
     * Snapshots the source declaration and detaches extension settings.
     *
     * @param title           title text provider
     * @param body            ordered source body entries, or null for none
     * @param buttons         ordered source button entries, or null for none
     * @param inputs          ordered source input entries, or null for none
     * @param layout          layout used by the platform renderer
     * @param options         native Escape and pause options, or null for defaults
     * @param renderer        registered renderer ID, or null for native
     * @param theme           registered theme identifier
     * @param rendererOptions opaque renderer-owned configuration, or null
     * @param refresh         optional logical refresh policy
     * @param canvas          optional typed Canvas declaration
     * @since 1.0.0
     */
    public ViewDefinition {
        Objects.requireNonNull(title, "Missing title");
        body = list(body);
        buttons = list(buttons);
        inputs = list(inputs);
        rendererOptions = rendererOptions == null ? null : rendererOptions.deepCopy();
    }

    /**
     * Copies the renderer-specific configuration.
     *
     * @return a detached payload, or null if no configuration was supplied
     * @since 1.0.0
     */
    @Override
    public @Nullable YamlElement rendererOptions() {
        return rendererOptions == null ? null : rendererOptions.deepCopy();
    }

    /**
     * A text provider reference. A missing type selects Lexel.
     *
     * @param type    registered provider ID, or null to use the built-in provider
     * @param payload provider-specific YAML copied on input and output
     * @since 1.0.0
     */
    public record Provider(
        @YamlNullable @Nullable String type,
        YamlElement payload
    ) {
        /**
         * Creates a provider reference with an independent payload snapshot.
         *
         * @param type    registered provider ID, or null to use the built-in provider
         * @param payload provider-specific YAML copied on input and output
         * @since 1.0.0
         */
        public Provider {
            payload = payload.deepCopy();
        }

        /**
         * Copies the provider-specific configuration.
         *
         * @return an independent copy of the original YAML payload
         * @since 1.0.0
         */
        @Override
        public YamlElement payload() {
            return payload.deepCopy();
        }
    }

    /**
     * An item provider reference. A missing type selects Itemel.
     *
     * @param provider extension compiler or sampling function
     * @since 1.0.0
     */
    public record Item(
        Provider provider
    ) {
    }

    /**
     * A body declaration before runtime visibility and list expansion.
     *
     * @since 1.0.0
     */
    public sealed interface Body permits Text, ItemBody, Include, Repeat, Animation, Track, Tween {
        /**
         * Reads the body's optional visibility condition.
         *
         * @return the condition, or null when the body is always visible
         * @since 1.0.0
         */
        default @Nullable Condition visibleWhen() {
            return null;
        }
    }

    /**
     * Renders one text body entry.
     *
     * @param text        text provider reference
     * @param visibleWhen condition for rendering the entry, or null for always visible
     * @since 1.0.0
     */
    public record Text(
        Provider text,
        @SerializedName("visible-when") @YamlNullable @Nullable Condition visibleWhen
    ) implements Body {
    }

    /**
     * Renders one item body entry.
     *
     * @param item        item provider reference
     * @param visibleWhen condition for rendering the entry, or null for always visible
     * @since 1.0.0
     */
    public record ItemBody(
        Item item,
        @SerializedName("visible-when") @YamlNullable @Nullable Condition visibleWhen
    ) implements Body {
    }

    /**
     * Expands a named body fragment at this position.
     *
     * @param fragment referenced body fragment ID
     * @since 1.0.0
     */
    public record Include(
        String fragment
    ) implements Body {
    }

    /**
     * Projects one text entry per visible list item on the current page.
     *
     * @param source      render-context key holding the list to repeat
     * @param text        text provider reference
     * @param pageSize    entries per page, or null for the schema default
     * @param visibleWhen condition for rendering the entry, or null for always visible
     * @since 1.0.0
     */
    public record Repeat(
        String source,
        Provider text,
        @SerializedName("page-size") @YamlNullable @Nullable Integer pageSize,
        @SerializedName("visible-when") @YamlNullable @Nullable Condition visibleWhen
    ) implements Body {
    }

    /**
     * Selects a compiled text frame from the frame's elapsed ticks.
     *
     * @param frames        ordered text frames copied into an immutable list
     * @param ticksPerFrame positive duration of each frame in owner ticks
     * @param repetitions   number of complete passes through the frames
     * @param visibleWhen   condition for rendering the entry, or null for always visible
     * @since 1.0.0
     */
    public record Animation(
        List<Provider> frames,
        @SerializedName("ticks-per-frame") Integer ticksPerFrame,
        Integer repetitions,
        @SerializedName("visible-when") @YamlNullable @Nullable Condition visibleWhen
    ) implements Body {
        /**
         * Snapshots the available animation frames.
         *
         * @param frames        ordered text frames copied into an immutable list
         * @param ticksPerFrame positive duration of each frame in owner ticks
         * @param repetitions   number of complete passes through the frames
         * @param visibleWhen   condition for rendering the entry, or null for always visible
         * @since 1.0.0
         */
        public Animation {
            frames = list(frames);
        }
    }

    /**
     * Named animation source. Text and item tracks also emit a body entry.
     *
     * @param id local track identifier
     * @param kind text, item, number or sprite
     * @param frames provider definitions or scalar values
     * @param ticksPerFrame positive duration in owner ticks
     * @param repetitions number of passes per cycle
     * @param loop repeat cycles indefinitely
     * @param autoStart null or true to start on entry
     * @param scope frame (default) or session
     * @param easing registered progress curve, or null for linear
     * @since 1.0.0
     */
    public record Track(
        String id,
        String kind,
        List<Provider> frames,
        @SerializedName("ticks-per-frame") int ticksPerFrame,
        int repetitions,
        boolean loop,
        @YamlNullable @Nullable String easing,
        @SerializedName("auto-start") @YamlNullable @Nullable Boolean autoStart,
        @YamlNullable @Nullable String scope
    ) implements Body {
        /**
         * Creates a frame-local track that starts on entry.
         *
         * @param id name
         * @param kind value kind
         * @param frames sources
         * @param ticksPerFrame frame duration
         * @param repetitions pass count
         * @param loop repeat indefinitely
         * @param easing curve name, or null for linear
         * @since 1.0.0
         */
        public Track(
            String id,
            String kind,
            List<Provider> frames,
            int ticksPerFrame,
            int repetitions,
            boolean loop,
            @Nullable String easing
        ) {
            this(id, kind, frames, ticksPerFrame, repetitions, loop, easing, null, null);
        }

        /**
         * Validates the name and snapshots the frame sources.
         *
         * @since 1.0.0
         */
        public Track {
            if (!id.matches("[a-zA-Z0-9_-]+")) throw new IllegalArgumentException("Invalid animation ID: " + id);
            frames = List.copyOf(frames);
        }
    }

    /**
     * Finite numeric interpolation with a literal or a state-bound destination.
     *
     * @param id name
     * @param from starting value
     * @param to literal target, mutually exclusive with target
     * @param target context key supplying a finite number
     * @param duration total ticks
     * @param easing registered curve (default linear)
     * @param autoStart start on entry (default true)
     * @param scope frame or session
     * @since 1.0.0
     */
    public record Tween(
        String id,
        double from,
        @YamlNullable @Nullable Double to,
        @YamlNullable @Nullable String target,
        long duration,
        @YamlNullable @Nullable String easing,
        @SerializedName("auto-start") @YamlNullable @Nullable Boolean autoStart,
        @YamlNullable @Nullable String scope
    ) implements Body {
        /**
         * Validates endpoints and rejects dependencies on sibling animations.
         *
         * @since 1.0.0
         */
        public Tween {
            if (!id.matches("[a-zA-Z0-9_-]+") || (to == null) == (target == null)
                || !Double.isFinite(from) || to != null && !Double.isFinite(to)
                || target != null && (target.isBlank() || target.startsWith("animation.")) || duration <= 0) {
                throw new IllegalArgumentException("Invalid tween: " + id);
            }
        }
    }

    /**
     * A typed comparison against a render context entry.
     *
     * @param context render-context key compared with the expected scalar
     * @param equals  expected scalar value
     * @since 1.0.0
     */
    public record Condition(
        String context,
        Scalar equals
    ) {
    }

    /**
     * A YAML string, number or boolean, preserving the scalar's Java value.
     *
     * @param value string, boolean or numeric YAML scalar
     * @since 1.0.0
     */
    public record Scalar(
        Object value
    ) {
        /**
         * Creates a scalar with its original YAML value type.
         *
         * @param value string, boolean or numeric YAML scalar
         * @throws IllegalArgumentException if the value is not a string, boolean or number
         * @since 1.0.0
         */
        public Scalar {
            if (!(value instanceof String || value instanceof Number || value instanceof Boolean)) {
                throw new IllegalArgumentException("Expected a string, number or boolean");
            }
        }
    }

    /**
     * An input initial value read as a literal string or a context reference.
     *
     * @since 1.0.0
     */
    public sealed interface TextValue permits Literal, Reference {
    }

    /**
     * Uses a literal string as the initial field value.
     *
     * @param value literal text used as the initial value
     * @since 1.0.0
     */
    public record Literal(
        String value
    ) implements TextValue {
    }

    /**
     * Reads the initial field value from a context entry.
     *
     * @param context render-context key holding the initial text
     * @since 1.0.0
     */
    public record Reference(
        String context
    ) implements TextValue {
    }

    /**
     * Input shape before labels and initial values are evaluated.
     *
     * @since 1.0.0
     */
    public sealed interface Input permits TextInput, BooleanInput, NumberInput, ChoiceInput {
        /**
         * Identifies the field in the current form.
         *
         * @return the field ID
         * @since 1.0.0
         */
        String id();

        /**
         * Supplies the field's label declaration.
         *
         * @return the label provider reference
         * @since 1.0.0
         */
        Provider label();
    }

    /**
     * Declares a single-line text field.
     *
     * @param id        declaration identifier
     * @param label     displayed label
     * @param initial   literal or context reference, or null for an empty field
     * @param maxLength maximum UTF-16 length, or null for the default
     * @since 1.0.0
     */
    public record TextInput(
        String id,
        Provider label,
        @YamlNullable @Nullable TextValue initial,
        @SerializedName("max-length") @YamlNullable @Nullable Integer maxLength
    ) implements Input {
    }

    /**
     * Declares a boolean toggle.
     *
     * @param id      declaration identifier
     * @param label   displayed label
     * @param initial initial toggle state, or null for false
     * @since 1.0.0
     */
    public record BooleanInput(
        String id,
        Provider label,
        @YamlNullable @Nullable Boolean initial
    ) implements Input {
    }

    /**
     * Declares a stepped numeric field.
     *
     * @param id      declaration identifier
     * @param label   displayed label
     * @param initial initial number, or null to use the minimum
     * @param min     minimum finite value
     * @param max     maximum finite value
     * @param step    positive finite increment
     * @since 1.0.0
     */
    public record NumberInput(
        String id,
        Provider label,
        @YamlNullable @Nullable Float initial,
        Float min,
        Float max,
        Float step
    ) implements Input {
    }

    /**
     * Declares an ordered selection of named choices.
     *
     * @param id      declaration identifier
     * @param label   displayed label
     * @param initial ID of the initially selected option
     * @param options ordered option IDs and their label declarations
     * @since 1.0.0
     */
    public record ChoiceInput(
        String id,
        Provider label,
        String initial,
        Map<String, Provider> options
    ) implements Input {
        /**
         * Creates an ordered selection of labeled options.
         *
         * @param id      declaration identifier
         * @param label   displayed label
         * @param initial ID of the initially selected option
         * @param options ordered option IDs and their label declarations
         * @since 1.0.0
         */
        public ChoiceInput {
            options = map(options);
        }
    }

    /**
     * An explicit button or a reference to a reusable preset.
     *
     * @since 1.0.0
     */
    public sealed interface Button permits ActionButton, PresetButton {
        /**
         * Supplies the explicit button label, if present.
         *
         * @return the label provider reference, or null to inherit the preset label
         * @since 1.0.0
         */
        @YamlNullable
        @Nullable Provider label();
    }

    /**
     * Declares a labeled button with a compiled action and input intent.
     *
     * @param id     optional declaration ID
     * @param label  displayed label
     * @param action action declaration or compiled implementation
     * @param intent input intent override, or null to use the schema default
     * @since 1.0.0
     */
    public record ActionButton(
        @YamlNullable @Nullable String id,
        Provider label,
        Action action,
        @YamlNullable @Nullable String intent
    ) implements Button {
        /**
         * Creates a button using the schema default intent.
         *
         * @param id     optional declaration ID
         * @param label  displayed label
         * @param action action declaration or compiled implementation
         * @since 1.0.0
         */
        public ActionButton(@Nullable String id, Provider label, Action action) {
            this(id, label, action, null);
        }
    }

    /**
     * References a button preset and optionally overrides its label.
     *
     * @param preset preset ID
     * @param label  label override, or null to inherit the preset label
     * @since 1.0.0
     */
    public record PresetButton(
        String preset,
        @YamlNullable @Nullable Provider label
    ) implements Button {
    }

    /**
     * An action declaration. Extensions own and validate their detached payload.
     *
     * @since 1.0.0
     */
    public sealed interface Action permits Submit, Sequence, SetState, RemoveState, Push, Replace, Callback, Message, Sound, Simple, Extension, Playback {
    }

    /**
     * Controls a named animation in the current frame.
     *
     * @param id local animation identifier
     * @param operation playback operation
     * @param tick absolute target for seek
     * @since 1.0.0
     */
    public record Playback(
        String id,
        String operation,
        @YamlNullable @Nullable Long tick
    ) implements Action {}

    /**
     * Runs the nested action after input validation.
     *
     * @param action action declaration or compiled implementation
     * @since 1.0.0
     */
    public record Submit(
        Action action
    ) implements Action {
    }

    /**
     * Runs the supplied actions in order until the session closes or the presentation revision changes.
     *
     * @param actions ordered actions
     * @since 1.0.0
     */
    public record Sequence(
        List<Action> actions
    ) implements Action {
        /**
         * Copies the actions into an immutable execution order.
         *
         * @param actions ordered actions
         * @since 1.0.0
         */
        public Sequence {
            actions = list(actions);
        }
    }

    /**
     * Writes a scalar into session state when activated.
     *
     * @param key   referenced key
     * @param value value supplied to this declaration
     * @since 1.0.0
     */
    public record SetState(
        String key,
        Scalar value
    ) implements Action {
    }

    /**
     * Removes a named session state value when activated.
     *
     * @param key referenced key
     * @since 1.0.0
     */
    public record RemoveState(
        String key
    ) implements Action {
    }

    /**
     * Opens a child frame and retains the parent frame.
     *
     * @param target  registered destination view ID
     * @param context child frame local values copied into an immutable map
     * @since 1.0.0
     */
    public record Push(
        String target,
        @YamlNullable Map<String, Scalar> context
    ) implements Action {
        /**
         * Creates a child navigation declaration with detached navigation arguments.
         *
         * @param target  registered destination view ID
         * @param context child frame local values copied into an immutable map
         * @since 1.0.0
         */
        public Push {
            context = map(context);
        }
    }

    /**
     * Replaces the active frame.
     *
     * @param target  registered destination view ID
     * @param context replacement frame local values copied into an immutable map
     * @since 1.0.0
     */
    public record Replace(
        String target,
        @YamlNullable Map<String, Scalar> context
    ) implements Action {
        /**
         * Creates a frame replacement declaration with detached navigation arguments.
         *
         * @param target  registered destination view ID
         * @param context replacement frame local values copied into an immutable map
         * @since 1.0.0
         */
        public Replace {
            context = map(context);
        }
    }

    /**
     * Registered callback reference. Only the callback owns the argument schema.
     *
     * @param id        declaration identifier
     * @param arguments detached callback or navigation arguments
     * @since 1.0.0
     */
    public record Callback(
        String id,
        @YamlNullable YamlMapping arguments
    ) implements Action {
        /**
         * References a registered callback and detaches its arguments.
         *
         * @param id        declaration identifier
         * @param arguments detached callback or navigation arguments
         * @since 1.0.0
         */
        public Callback {
            Objects.requireNonNull(id, "Missing callback ID");
            arguments = arguments == null ? new YamlMapping() : arguments.deepCopy();
        }

        /**
         * Copies the arguments supplied to the registered callback.
         *
         * @return an independent mapping of callback arguments
         * @since 1.0.0
         */
        @Override
        public YamlMapping arguments() {
            return arguments.deepCopy();
        }
    }

    /**
     * Sends a Lexel message rendered with the displayed context.
     *
     * @param text Lexel text source evaluated against the displayed context
     * @since 1.0.0
     */
    public record Message(
        String text
    ) implements Action {
    }

    /**
     * Plays a sound identified by its Adventure key.
     *
     * @param key namespaced Adventure sound key
     * @since 1.0.0
     */
    public record Sound(
        String key
    ) implements Action {
    }

    /**
     * Built-in actions that require no additional payload.
     *
     * @since 1.0.0
     */
    public enum Simple implements Action {
        /**
         * Restores the parent frame.
         *
         * @since 1.0.0
         */
        BACK,
        /**
         * Ends the logical session.
         *
         * @since 1.0.0
         */
        CLOSE,
        /**
         * Requests an explicit refresh.
         *
         * @since 1.0.0
         */
        REFRESH,
        /**
         * Moves the frame's list projection forward by one page.
         *
         * @since 1.0.0
         */
        NEXT_PAGE,
        /**
         * Moves the frame's list projection back by one page.
         *
         * @since 1.0.0
         */
        PREVIOUS_PAGE;

        /**
         * Resolves a built-in action by its YAML tag.
         *
         * @param type schema type identifier
         * @return the built-in action matching the wire name, or null
         * @since 1.0.0
         */
        public static @Nullable Simple fromWireName(String type) {
            for (var action : values()) {
                if (action.name().toLowerCase(Locale.ROOT).replace('_', '-').equals(type)) return action;
            }
            return null;
        }
    }

    /**
     * An action compiled by a registered extension provider.
     *
     * @param provider registered action provider and its detached payload
     * @since 1.0.0
     */
    public record Extension(
        Provider provider
    ) implements Action {
    }

    /**
     * Declares a native dialog kind and column count.
     *
     * @param type    native dialog kind, or null to select automatically
     * @param columns native button columns, or null for one
     * @since 1.0.0
     */
    public record Layout(
        @YamlNullable @Nullable String type,
        @YamlNullable @Nullable Integer columns
    ) {
    }

    /**
     * Declares native Escape and pause behavior.
     *
     * @param canCloseWithEscape whether Escape can close the dialog, or null for the schema default
     * @param pause              whether to request a pause, or null to use the default
     * @since 1.0.0
     */
    public record Options(
        @SerializedName("can-close-with-escape") @YamlNullable @Nullable Boolean canCloseWithEscape,
        @YamlNullable @Nullable Boolean pause
    ) {
    }

    /**
     * Declares logical refresh behavior for a view.
     *
     * @param policy           policy used by this operation
     * @param watch            invalidation keys, with an empty list matching all keys
     * @param minIntervalTicks minimum interval between evaluations, or null for the default
     * @param safety           automatic presentation policy, or null for owned-only
     * @since 1.0.0
     */
    public record Refresh(
        String policy,
        @YamlNullable List<String> watch,
        @SerializedName("min-interval-ticks") @YamlNullable @Nullable Integer minIntervalTicks,
        @YamlNullable @Nullable String safety
    ) {
        /**
         * Creates a refresh declaration with default ownership checks.
         *
         * @param policy           logical refresh policy
         * @param watch            keys to watch, or null to match all
         * @param minIntervalTicks minimum evaluation interval, or null for the default
         * @since 1.0.0
         */
        public Refresh(String policy, @Nullable List<String> watch, @Nullable Integer minIntervalTicks) {
            this(policy, watch, minIntervalTicks, null);
        }

        /**
         * Creates a refresh declaration with a snapshot of its watched keys.
         *
         * @param policy           policy used by this operation
         * @param watch            invalidation keys, with an empty list matching all keys
         * @param minIntervalTicks minimum interval between evaluations, or null for the default
         * @param safety           automatic presentation policy, or null for owned-only
         * @since 1.0.0
         */
        public Refresh {
            watch = list(watch);
        }
    }

    static <T> List<T> list(@Nullable List<T> values) {
        return values == null ? List.of() : List.copyOf(values);
    }

    static <T> Map<String, T> map(@Nullable Map<String, T> values) {
        if (values == null) return Map.of();
        values.values().forEach(Objects::requireNonNull);
        return Collections.unmodifiableMap(new LinkedHashMap<>(values));
    }
}
