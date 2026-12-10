package io.github.toxicity188.viewel.definition;

import io.github.toxicity188.gaml.annotation.YamlNullable;
import io.github.toxicity188.gaml.annotation.SerializedName;
import io.github.toxicity188.gaml.tree.YamlElement;
import io.github.toxicity188.gaml.tree.YamlMapping;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Version-one view declaration. Collections are ordered snapshots, and extension payloads are detached.
 *
 * @param title title text provider
 * @param body ordered body declarations, empty when omitted
 * @param buttons ordered button declarations, empty when omitted
 * @param inputs ordered input declarations, empty when omitted
 * @param layout native dialog layout, or null for the default
 * @param options native dialog options, or null for the defaults
 * @param refresh refresh policy, or null for the default
 * @param renderer renderer ID, or null for native
 * @param canvas Canvas declaration, or null for other renderers
 * @param theme Canvas theme override, or null for the default
 * @param rendererOptions renderer-owned payload, or null
 */
public record ViewDefinition(Provider title, @YamlNullable List<Body> body, @YamlNullable List<Button> buttons, @YamlNullable List<Input> inputs,
                             @YamlNullable @Nullable Layout layout, @YamlNullable @Nullable Options options, @YamlNullable @Nullable Refresh refresh,
                             @YamlNullable @Nullable String renderer, @YamlNullable @Nullable CanvasDefinition canvas, @YamlNullable @Nullable String theme,
                             @SerializedName("renderer-options") @YamlNullable @Nullable YamlElement rendererOptions) {
    public ViewDefinition {
        Objects.requireNonNull(title, "Missing title");
        body = list(body);
        buttons = list(buttons);
        inputs = list(inputs);
        rendererOptions = rendererOptions == null ? null : rendererOptions.deepCopy();
    }

    @Override
    public @Nullable YamlElement rendererOptions() {
        return rendererOptions == null ? null : rendererOptions.deepCopy();
    }

    /** A text provider reference. A missing type selects Lexel. */
    public record Provider(@YamlNullable @Nullable String type, YamlElement payload) {
        public Provider {
            payload = payload.deepCopy();
        }

        @Override
        public YamlElement payload() {
            return payload.deepCopy();
        }
    }

    /** An item provider reference. A missing type selects Itemel. */
    public record Item(Provider provider) {}

    /** A body declaration before runtime visibility and list expansion. */
    public sealed interface Body permits Text, ItemBody, Include, Repeat, Animation {
        default @Nullable Condition visibleWhen() { return null; }
    }

    public record Text(Provider text, @SerializedName("visible-when") @YamlNullable @Nullable Condition visibleWhen) implements Body {}
    public record ItemBody(Item item, @SerializedName("visible-when") @YamlNullable @Nullable Condition visibleWhen) implements Body {}
    public record Include(String fragment) implements Body {}
    public record Repeat(String source, Provider text, @SerializedName("page-size") @YamlNullable @Nullable Integer pageSize,
                         @SerializedName("visible-when") @YamlNullable @Nullable Condition visibleWhen) implements Body {}
    public record Animation(List<Provider> frames, @SerializedName("ticks-per-frame") Integer ticksPerFrame,
                            Integer repetitions,
                            @SerializedName("visible-when") @YamlNullable @Nullable Condition visibleWhen) implements Body {
        public Animation { frames = list(frames); }
    }

    /** A typed comparison against a render context entry. */
    public record Condition(String context, Scalar equals) {}

    /** A YAML string, number or boolean, preserving the scalar's Java value. */
    public record Scalar(Object value) {
        public Scalar {
            if (!(value instanceof String || value instanceof Number || value instanceof Boolean)) {
                throw new IllegalArgumentException("Expected a string, number or boolean");
            }
        }
    }

    /** An input initial value read as a literal string or a context reference. */
    public sealed interface TextValue permits Literal, Reference {}
    public record Literal(String value) implements TextValue {}
    public record Reference(String context) implements TextValue {}

    /** Input shape before labels and initial values are evaluated. */
    public sealed interface Input permits TextInput, BooleanInput, NumberInput, ChoiceInput {
        String id();
        Provider label();
    }

    public record TextInput(String id, Provider label, @YamlNullable @Nullable TextValue initial,
                            @SerializedName("max-length") @YamlNullable @Nullable Integer maxLength) implements Input {}
    public record BooleanInput(String id, Provider label, @YamlNullable @Nullable Boolean initial) implements Input {}
    public record NumberInput(String id, Provider label, @YamlNullable @Nullable Float initial, Float min,
                              Float max, Float step) implements Input {}
    public record ChoiceInput(String id, Provider label, String initial, Map<String, Provider> options) implements Input {
        public ChoiceInput { options = map(options); }
    }

    /** An explicit button or a reference to a reusable preset. */
    public sealed interface Button permits ActionButton, PresetButton {
        @YamlNullable @Nullable Provider label();
    }

    public record ActionButton(@YamlNullable @Nullable String id, Provider label, Action action,
                               @YamlNullable @Nullable String intent) implements Button {
        /** Creates a button using the schema default intent. */
        public ActionButton(@Nullable String id, Provider label, Action action) {
            this(id, label, action, null);
        }
    }
    public record PresetButton(String preset, @YamlNullable @Nullable Provider label) implements Button {}

    /** An action declaration. Extensions own and validate their detached payload. */
    public sealed interface Action permits Submit, Sequence, SetState, RemoveState, Push, Replace, Callback, Message, Sound, Simple, Extension {}
    public record Submit(Action action) implements Action {}
    public record Sequence(List<Action> actions) implements Action {
        public Sequence { actions = list(actions); }
    }
    public record SetState(String key, Scalar value) implements Action {}
    public record RemoveState(String key) implements Action {}
    public record Push(String target, @YamlNullable Map<String, Scalar> context) implements Action {
        public Push { context = map(context); }
    }
    public record Replace(String target, @YamlNullable Map<String, Scalar> context) implements Action {
        public Replace { context = map(context); }
    }
    /** Registered callback reference. Only the callback owns the argument schema. */
    public record Callback(String id, @YamlNullable YamlMapping arguments) implements Action {
        public Callback {
            Objects.requireNonNull(id, "Missing callback ID");
            arguments = arguments == null ? new YamlMapping() : arguments.deepCopy();
        }
        @Override public YamlMapping arguments() { return arguments.deepCopy(); }
    }

    /** Sends a Lexel message rendered with the displayed context. */
    public record Message(String text) implements Action {}

    /** Plays a sound identified by its Adventure key. */
    public record Sound(String key) implements Action {}

    public enum Simple implements Action {
        BACK, CLOSE, REFRESH, NEXT_PAGE, PREVIOUS_PAGE;

        /** @return the built-in action matching the wire name, or null */
        public static @Nullable Simple fromWireName(String type) {
            for (var action : values()) {
                if (action.name().toLowerCase(java.util.Locale.ROOT).replace('_', '-').equals(type)) return action;
            }
            return null;
        }
    }
    public record Extension(Provider provider) implements Action {}

    public record Layout(@YamlNullable @Nullable String type, @YamlNullable @Nullable Integer columns) {}
    public record Options(@SerializedName("can-close-with-escape") @YamlNullable @Nullable Boolean canCloseWithEscape,
                          @YamlNullable @Nullable Boolean pause) {}
    public record Refresh(String policy, @YamlNullable List<String> watch,
                          @SerializedName("min-interval-ticks") @YamlNullable @Nullable Integer minIntervalTicks) {
        public Refresh { watch = list(watch); }
    }

    static <T> List<T> list(@Nullable List<T> values) {
        return values == null ? List.of() : List.copyOf(values);
    }

    static <T> Map<String,T> map(@Nullable Map<String,T> values) {
        if (values == null) return Map.of();
        values.values().forEach(Objects::requireNonNull);
        return Collections.unmodifiableMap(new LinkedHashMap<>(values));
    }
}
