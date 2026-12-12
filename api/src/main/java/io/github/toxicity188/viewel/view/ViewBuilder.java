/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.view;

import io.github.toxicity188.itemel.ItemTemplate;
import io.github.toxicity188.lexel.ComponentTemplate;
import io.github.toxicity188.lexel.context.Context;
import io.github.toxicity188.viewel.action.ActionIntent;
import io.github.toxicity188.viewel.action.ViewAction;
import io.github.toxicity188.viewel.layout.CanvasLayout;
import io.github.toxicity188.viewel.session.ViewSession;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.UnaryOperator;

/**
 * Builds a reusable text and button template from compiled Lexel components.
 *
 * @param <P> player type
 * @param <I> platform item type
 * @since 1.0.0
 */
public final class ViewBuilder<P, I> {
    private final ComponentTemplate<P> title;
    private ViewContent.Layout layout = ViewContent.Layout.DEFAULT;
    private CanvasLayout canvas;
    private Map<String, ComponentTemplate<P>> captions = Map.of();

    /**
     * Projects this view onto the supplied scene when the host confirms the matching resource pack.
     *
     * @param scene resolved Canvas layout
     * @return this builder
     * @since 1.0.0
     */
    public ViewBuilder<P, I> canvas(CanvasLayout scene) {
        return canvas(scene, Map.of());
    }

    /**
     * Binds compiled Lexel captions without adding decorative text to the native form.
     *
     * @param scene  resolved Canvas layout
     * @param labels caption templates keyed by caption ID
     * @return this builder
     * @since 1.0.0
     */
    public ViewBuilder<P, I> canvas(CanvasLayout scene, Map<String, ComponentTemplate<P>> labels) {
        canvas = Objects.requireNonNull(scene);
        captions = Map.copyOf(labels);
        return this;
    }

    /**
     * Sets the native layout used by the built template.
     *
     * @param layout native dialog layout
     * @return this builder
     * @since 1.0.0
     */
    public ViewBuilder<P, I> layout(ViewContent.Layout layout) {
        this.layout = Objects.requireNonNull(layout);
        return this;
    }

    private final List<BiFunction<P, Context, List<ViewContent.Body<I>>>> body = new ArrayList<>();

    /**
     * Adds a group evaluated once per render and appended in encounter order.
     *
     * @param group render operation producing body entries
     * @return this builder
     * @since 1.0.0
     */
    public ViewBuilder<P, I> group(BiFunction<P, Context, List<ViewContent.Body<I>>> group) {
        body.add(Objects.requireNonNull(group));
        return this;
    }

    private final List<ButtonTemplate<P>> buttons = new ArrayList<>();
    private final List<BiFunction<P, Context, ViewContent.Input>> inputs = new ArrayList<>();

    /**
     * Adds an input evaluated for each render.
     *
     * @param input operation producing a rendered field
     * @return this builder
     * @since 1.0.0
     */
    public ViewBuilder<P, I> input(BiFunction<P, Context, ViewContent.Input> input) {
        inputs.add(Objects.requireNonNull(input));
        return this;
    }

    /**
     * Reusable code-defined button.
     *
     * @param label   template evaluated using the rendered context
     * @param tooltip optional template for hover text
     * @param width   native button width
     * @param intent  input handling
     * @param action  action executed after validation
     * @param <P>     player type
     * @since 1.0.0
     */
    public record ButtonTemplate<P>(
        ComponentTemplate<P> label,
        @Nullable ComponentTemplate<P> tooltip,
        int width,
        ActionIntent intent,
        ViewAction<P> action
    ) {
        /**
         * Creates a reusable button template.
         *
         * @param label   displayed label
         * @param tooltip optional hover text
         * @param width   width in logical pixels
         * @param intent  input validation intent
         * @param action  action declaration or compiled implementation
         * @throws IllegalArgumentException if the width is outside the supported range
         * @since 1.0.0
         */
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

    /**
     * Creates a builder with a compiled title template.
     *
     * @param title title rendered with the current context
     * @since 1.0.0
     */
    public ViewBuilder(ComponentTemplate<P> title) {
        this.title = Objects.requireNonNull(title);
    }

    /**
     * Adds a text body entry.
     *
     * @param text compiled text template
     * @return this builder
     * @since 1.0.0
     */
    public ViewBuilder<P, I> text(ComponentTemplate<P> text) {
        Objects.requireNonNull(text);
        body.add((p, c) -> List.of(new ViewContent.Text<>(text.build(p, c))));
        return this;
    }

    /**
     * Adds an item body entry using a caller-supplied ownership boundary.
     *
     * @param template compiled item template
     * @param copy     operation that copies or otherwise detaches the rendered item
     * @return this builder
     * @since 1.0.0
     */
    public ViewBuilder<P, I> item(ItemTemplate<P, I> template, UnaryOperator<I> copy) {
        Objects.requireNonNull(template);
        Objects.requireNonNull(copy);
        body.add((p, c) -> List.of(new ViewContent.Item<>(copy.apply(template.build(p, c)))));
        return this;
    }

    /**
     * Adds a button using the legacy session and displayed-context callback. The button validates the form before the callback runs.
     *
     * @param label  compiled label template
     * @param action owner-thread callback
     * @return this builder
     * @since 1.0.0
     */
    public ViewBuilder<P, I> button(ComponentTemplate<P> label, BiConsumer<ViewSession<P>, Context> action) {
        Objects.requireNonNull(action);
        return button(label, ActionIntent.SUBMIT, context -> action.accept(context.session(), context.displayed()));
    }

    /**
     * Adds a button with an explicit input intent and an owner-thread action.
     *
     * @param label  displayed label
     * @param intent input validation intent
     * @param action action declaration or compiled implementation
     * @return this builder
     * @since 1.0.0
     */
    public ViewBuilder<P, I> button(ComponentTemplate<P> label, ActionIntent intent, ViewAction<P> action) {
        return button(new ButtonTemplate<>(label, null, 150, intent, action));
    }

    /**
     * Adds an already compiled button template.
     *
     * @param button compiled button template
     * @return this builder
     * @since 1.0.0
     */
    public ViewBuilder<P, I> button(ButtonTemplate<P> button) {
        buttons.add(Objects.requireNonNull(button));
        return this;
    }

    /**
     * Snapshots the configured entries and returns a reusable logical template.
     *
     * @return the compiled template
     * @since 1.0.0
     */
    public ViewTemplate<P, I> build() {
        var lines = List.copyOf(body);
        var actions = List.copyOf(buttons);
        var form = List.copyOf(inputs);
        var presentation = layout;
        ViewTemplate<P, I> template = (player, context) -> new ViewContent<>(title.build(player, context),
            renderBody(lines, player, context),
            actions.stream().map(button -> button.render(player, context)).toList(),
            form.stream().map(input -> input.apply(player, context)).toList(), presentation);
        return canvas == null ? template : template.withCanvas(canvas, captions);
    }

    private static <P, I> List<ViewContent.Body<I>> renderBody(
        List<BiFunction<P, Context, List<ViewContent.Body<I>>>> groups, P player, Context context) {
        var result = new ArrayList<ViewContent.Body<I>>();
        for (var group : groups) {
            var elements = group.apply(player, context);
            if (elements.size() > 1024 - result.size()) throw new IllegalArgumentException("Body element limit exceeded");
            result.addAll(elements);
        }
        return result;
    }

    /**
     * Appends fixed text without parsing markup.
     *
     * @param text immutable text
     * @return this builder
     * @since 1.0.0
     */
    public ViewBuilder<P, I> text(Component text) {
        Objects.requireNonNull(text);
        return text((player, context) -> text);
    }

    /**
     * Snapshots an item now and makes a fresh copy on every render.
     *
     * @param item source item
     * @param copy independent copy operation, or identity for immutable items
     * @return this builder
     * @since 1.0.0
     */
    public ViewBuilder<P, I> itemSnapshot(I item, UnaryOperator<I> copy) {
        var snapshot = Objects.requireNonNull(copy.apply(Objects.requireNonNull(item)));
        return item((player, context) -> snapshot, copy);
    }

    /**
     * Adds a fixed input declaration.
     *
     * @param input immutable field definition
     * @return this builder
     * @since 1.0.0
     */
    public ViewBuilder<P, I> input(ViewContent.Input input) {
        Objects.requireNonNull(input);
        return input((player, context) -> input);
    }

    /**
     * Adds a submit button with a fixed label.
     *
     * @param label immutable label
     * @param action guarded action receiving validated inputs
     * @return this builder
     * @since 1.0.0
     */
    public ViewBuilder<P, I> button(Component label, ViewAction<P> action) {
        return button(label, ActionIntent.SUBMIT, action);
    }

    /**
     * Adds a fixed label with explicit input handling.
     *
     * @param label immutable label
     * @param intent input handling policy
     * @param action guarded callback
     * @return this builder
     * @since 1.0.0
     */
    public ViewBuilder<P, I> button(Component label, ActionIntent intent, ViewAction<P> action) {
        Objects.requireNonNull(label);
        return button((player, context) -> label, intent, action);
    }
}
