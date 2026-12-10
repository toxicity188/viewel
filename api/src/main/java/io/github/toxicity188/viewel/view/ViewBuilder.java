package io.github.toxicity188.viewel.view;

import io.github.toxicity188.viewel.layout.CanvasLayout;
import io.github.toxicity188.viewel.session.ViewSession;

import io.github.toxicity188.lexel.ComponentTemplate;
import io.github.toxicity188.lexel.context.Context;
import java.util.*;
import java.util.function.BiConsumer;
import io.github.toxicity188.viewel.action.ActionIntent;
import io.github.toxicity188.viewel.action.ViewAction;
import org.jetbrains.annotations.Nullable;

/** Builds a reusable text and button template from compiled Lexel components. */
public final class ViewBuilder<P,I> {
    private final ComponentTemplate<P> title;
    private ViewContent.Layout layout = ViewContent.Layout.DEFAULT;
    private CanvasLayout canvas;
    private java.util.Map<String,ComponentTemplate<P>> captions=java.util.Map.of();
    /** Projects this view onto the supplied scene when the host confirms the matching resource pack. */
    public ViewBuilder<P,I> canvas(CanvasLayout scene) { return canvas(scene,java.util.Map.of()); }
    /** Binds compiled Lexel captions without adding decorative text to the native form. */
    public ViewBuilder<P,I> canvas(CanvasLayout scene, java.util.Map<String,ComponentTemplate<P>> labels) { canvas=Objects.requireNonNull(scene); captions=java.util.Map.copyOf(labels); return this; }
    public ViewBuilder<P,I> layout(ViewContent.Layout layout) { this.layout = Objects.requireNonNull(layout); return this; }
    private final List<java.util.function.BiFunction<P,Context,List<ViewContent.Body<I>>>> body = new ArrayList<>();
    public ViewBuilder<P,I> group(java.util.function.BiFunction<P,Context,List<ViewContent.Body<I>>> group) {
        body.add(Objects.requireNonNull(group));
        return this;
    }
    private final List<ButtonTemplate<P>> buttons = new ArrayList<>();
    private final List<java.util.function.BiFunction<P,Context,ViewContent.Input>> inputs = new ArrayList<>();
    public ViewBuilder<P,I> input(java.util.function.BiFunction<P,Context,ViewContent.Input> input) {
        inputs.add(Objects.requireNonNull(input));
        return this;
    }
    /**
     * Reusable code-defined button.
     *
     * @param label template evaluated using the rendered context
     * @param tooltip optional template for hover text
     * @param width native button width
     * @param intent input handling
     * @param action action executed after validation
     * @param <P> player type
     */
    public record ButtonTemplate<P>(ComponentTemplate<P> label, @Nullable ComponentTemplate<P> tooltip,
                                    int width, ActionIntent intent, ViewAction<P> action) {
        public ButtonTemplate {
            Objects.requireNonNull(label);
            Objects.requireNonNull(intent);
            Objects.requireNonNull(action);
            if (width < 1 || width > 1024) throw new IllegalArgumentException("Invalid button width");
        }

        private ViewContent.Button<P> render(P player, Context context) {
            return new ViewContent.Button<>(label.build(player, context), action,
                    tooltip == null ? null : tooltip.build(player, context), width, intent);
        }
    }

    public ViewBuilder(ComponentTemplate<P> title) { this.title = Objects.requireNonNull(title); }
    public ViewBuilder<P,I> text(ComponentTemplate<P> text) {
        Objects.requireNonNull(text);
        body.add((p,c) -> List.of(new ViewContent.Text<>(text.build(p,c))));
        return this;
    }
    public ViewBuilder<P,I> item(io.github.toxicity188.itemel.ItemTemplate<P,I> template, java.util.function.UnaryOperator<I> copy) {
        Objects.requireNonNull(template);
        Objects.requireNonNull(copy);
        body.add((p,c) -> List.of(new ViewContent.Item<>(copy.apply(template.build(p,c)))));
        return this;
    }
    public ViewBuilder<P,I> button(ComponentTemplate<P> label, BiConsumer<ViewSession<P>,Context> action) {
        Objects.requireNonNull(action);
        return button(label, ActionIntent.SUBMIT, context -> action.accept(context.session(), context.displayed()));
    }

    /** Adds a button with an explicit input intent and an owner-thread action. */
    public ViewBuilder<P,I> button(ComponentTemplate<P> label, ActionIntent intent, ViewAction<P> action) {
        return button(new ButtonTemplate<>(label, null, 150, intent, action));
    }

    /** Adds an already compiled button template. */
    public ViewBuilder<P,I> button(ButtonTemplate<P> button) {
        buttons.add(Objects.requireNonNull(button));
        return this;
    }

    public ViewTemplate<P,I> build() {
        var lines = List.copyOf(body);
        var actions = List.copyOf(buttons);
        var form = List.copyOf(inputs);
        var presentation = layout;
        ViewTemplate<P,I> template = (player, context) -> new ViewContent<>(title.build(player, context),
                renderBody(lines,player,context),
                actions.stream().map(button -> button.render(player, context)).toList(),
                form.stream().map(input -> input.apply(player, context)).toList(), presentation);
        return canvas==null ? template : template.withCanvas(canvas,captions);
    }
    private static <P,I> List<ViewContent.Body<I>> renderBody(
            List<java.util.function.BiFunction<P,Context,List<ViewContent.Body<I>>>> groups,P player,Context context) {
        var result = new ArrayList<ViewContent.Body<I>>();
        for (var group : groups) {
            var elements = group.apply(player,context);
            if (elements.size() > 1024-result.size()) throw new IllegalArgumentException("Body element limit exceeded");
            result.addAll(elements);
        }
        return result;
    }
}
