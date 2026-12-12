/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel;

import io.github.toxicity188.gaml.Gaml;
import io.github.toxicity188.gaml.reflect.TypeToken;
import io.github.toxicity188.gaml.tree.YamlElement;
import io.github.toxicity188.itemel.ItemTemplate;
import io.github.toxicity188.lexel.ComponentTemplate;
import io.github.toxicity188.lexel.context.Context;
import io.github.toxicity188.viewel.action.ViewAction;
import io.github.toxicity188.viewel.animation.AnimationTemplate;
import io.github.toxicity188.viewel.definition.ViewBundle;
import io.github.toxicity188.viewel.provider.ActionProvider;
import io.github.toxicity188.viewel.provider.ItemProvider;
import io.github.toxicity188.viewel.provider.TextProvider;
import io.github.toxicity188.viewel.render.Renderer;
import io.github.toxicity188.viewel.render.RendererProvider;
import io.github.toxicity188.viewel.session.ViewLifecycle;
import io.github.toxicity188.viewel.state.ComputedState;
import io.github.toxicity188.viewel.view.ViewTemplate;

import java.util.Map;
import java.util.Objects;
import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * Collects registrations during single-threaded host initialization. Each engine snapshots the
 * registrations but shares the supplied objects. Bulk methods register entries in iteration order
 * with the same checks as individual calls. Earlier registrations remain if a later entry fails.
 * Typed providers bind each declaration during compilation and return reusable plans.
 *
 * @param <P> player type
 * @param <I> item type
 * @since 1.0.0
 */
public interface ViewelBuilder<P, I> {
    /**
     * Returns the binder used to compile declarations.
     *
     * @return the shared declaration binder
     * @since 1.0.0
     */
    Gaml gaml();

    /**
     * Registers a compiler for extension text declarations.
     *
     * @param id       unique namespaced text provider ID
     * @param provider provider invoked on a detached payload during compilation
     * @return this builder
     * @throws IllegalArgumentException if the ID is invalid or already registered
     * @since 1.0.0
     */
    ViewelBuilder<P, I> textProvider(String id, Function<YamlElement, ComponentTemplate<P>> provider);

    /**
     * Registers a compiler for extension text declarations.
     *
     * @param id       unique namespaced text provider ID
     * @param provider provider invoked on a detached payload during compilation
     * @return this builder
     * @throws IllegalArgumentException if the ID is invalid or already registered
     * @since 1.0.0
     */
    ViewelBuilder<P, I> textProvider(String id, TextProvider<P, I> provider);

    /**
     * Compiles a typed text declaration using the shared binder.
     *
     * @param id unique namespaced ID
     * @param type configuration class
     * @param provider compiler of the reusable plan
     * @param <T> configuration type
     * @return this builder
     * @throws IllegalArgumentException if the ID is invalid or already registered
     * @since 1.0.0
     */
    default <T> ViewelBuilder<P, I> textProvider(String id, Class<T> type, Function<T, ComponentTemplate<P>> provider) {
        return textProvider(id, TypeToken.get(type), provider);
    }

    /**
     * Compiles a typed text declaration using the shared binder.
     *
     * @param id unique namespaced ID
     * @param type exact configuration type
     * @param provider compiler of the reusable plan
     * @param <T> configuration type
     * @return this builder
     * @throws IllegalArgumentException if the ID is invalid or already registered
     * @since 1.0.0
     */
    default <T> ViewelBuilder<P, I> textProvider(String id, TypeToken<T> type, Function<T, ComponentTemplate<P>> provider) {
        Objects.requireNonNull(type);
        Objects.requireNonNull(provider);
        return textProvider(id, (payload, context) -> provider.apply(context.bind(payload, type)));
    }

    /**
     * Registers text providers supplied by the host.
     *
     * @param entries registrations keyed by ID
     * @return this builder
     * @throws IllegalArgumentException if an ID is invalid or already registered
     * @since 1.0.0
     */
    default ViewelBuilder<P, I> textProviders(Map<String, ? extends TextProvider<P, I>> entries) {
        entries.forEach(this::textProvider);
        return this;
    }

    /**
     * Registers a compiler for extension item declarations.
     *
     * @param id       unique namespaced item provider ID
     * @param provider provider invoked on a detached payload during compilation
     * @return this builder
     * @throws IllegalArgumentException if the ID is invalid or already registered
     * @since 1.0.0
     */
    ViewelBuilder<P, I> itemProvider(String id, Function<YamlElement, ItemTemplate<P, I>> provider);

    /**
     * Registers a compiler for extension item declarations.
     *
     * @param id       unique namespaced item provider ID
     * @param provider provider invoked on a detached payload during compilation
     * @return this builder
     * @throws IllegalArgumentException if the ID is invalid or already registered
     * @since 1.0.0
     */
    ViewelBuilder<P, I> itemProvider(String id, ItemProvider<P, I> provider);

    /**
     * Compiles a typed item declaration using the shared binder.
     *
     * @param id unique namespaced ID
     * @param type configuration class
     * @param provider compiler of the reusable plan
     * @param <T> configuration type
     * @return this builder
     * @throws IllegalArgumentException if the ID is invalid or already registered
     * @since 1.0.0
     */
    default <T> ViewelBuilder<P, I> itemProvider(String id, Class<T> type, Function<T, ItemTemplate<P, I>> provider) {
        return itemProvider(id, TypeToken.get(type), provider);
    }

    /**
     * Compiles a typed item declaration using the shared binder.
     *
     * @param id unique namespaced ID
     * @param type exact configuration type
     * @param provider compiler of the reusable plan
     * @param <T> configuration type
     * @return this builder
     * @throws IllegalArgumentException if the ID is invalid or already registered
     * @since 1.0.0
     */
    default <T> ViewelBuilder<P, I> itemProvider(String id, TypeToken<T> type, Function<T, ItemTemplate<P, I>> provider) {
        Objects.requireNonNull(type);
        Objects.requireNonNull(provider);
        return itemProvider(id, (payload, context) -> provider.apply(context.bind(payload, type)));
    }

    /**
     * Registers item providers supplied by the host.
     *
     * @param entries registrations keyed by ID
     * @return this builder
     * @throws IllegalArgumentException if an ID is invalid or already registered
     * @since 1.0.0
     */
    default ViewelBuilder<P, I> itemProviders(Map<String, ? extends ItemProvider<P, I>> entries) {
        entries.forEach(this::itemProvider);
        return this;
    }

    /**
     * Registers a compiler for extension action declarations.
     *
     * @param id       unique namespaced action provider ID
     * @param provider provider invoked on a detached payload during compilation
     * @return this builder
     * @throws IllegalArgumentException if the ID is invalid or already registered
     * @since 1.0.0
     */
    ViewelBuilder<P, I> actionProvider(String id, Function<YamlElement, ViewAction<P>> provider);

    /**
     * Registers a compiler for extension action declarations.
     *
     * @param id       unique namespaced action provider ID
     * @param provider provider invoked on a detached payload during compilation
     * @return this builder
     * @throws IllegalArgumentException if the ID is invalid or already registered
     * @since 1.0.0
     */
    ViewelBuilder<P, I> actionProvider(String id, ActionProvider<P, I> provider);

    /**
     * Compiles a typed action declaration using the shared binder.
     *
     * @param id unique namespaced ID
     * @param type configuration class
     * @param provider compiler of the reusable plan
     * @param <T> configuration type
     * @return this builder
     * @throws IllegalArgumentException if the ID is invalid or already registered
     * @since 1.0.0
     */
    default <T> ViewelBuilder<P, I> actionProvider(String id, Class<T> type, Function<T, ViewAction<P>> provider) {
        return actionProvider(id, TypeToken.get(type), provider);
    }

    /**
     * Compiles a typed action declaration using the shared binder.
     *
     * @param id unique namespaced ID
     * @param type exact configuration type
     * @param provider compiler of the reusable plan
     * @param <T> configuration type
     * @return this builder
     * @throws IllegalArgumentException if the ID is invalid or already registered
     * @since 1.0.0
     */
    default <T> ViewelBuilder<P, I> actionProvider(String id, TypeToken<T> type, Function<T, ViewAction<P>> provider) {
        Objects.requireNonNull(type);
        Objects.requireNonNull(provider);
        return actionProvider(id, (payload, context) -> provider.apply(context.bind(payload, type)));
    }

    /**
     * Registers action providers supplied by the host.
     *
     * @param entries registrations keyed by ID
     * @return this builder
     * @throws IllegalArgumentException if an ID is invalid or already registered
     * @since 1.0.0
     */
    default ViewelBuilder<P, I> actionProviders(Map<String, ? extends ActionProvider<P, I>> entries) {
        entries.forEach(this::actionProvider);
        return this;
    }

    /**
     * Registers a renderer that compiles a typed configuration.
     *
     * @param id       stable namespaced renderer ID
     * @param gaml     binder for the extension's configuration
     * @param type     expected configuration type
     * @param provider compiles a reusable renderer from the configuration
     * @param <T>      configuration type
     * @return this builder
     * @throws IllegalArgumentException if the renderer ID is reserved, invalid or already registered
     * @since 1.0.0
     */
    <T> ViewelBuilder<P, I> renderer(
        String id,
        Gaml gaml,
        TypeToken<T> type,
        Function<T, Renderer<P, I>> provider
    );

    /**
     * Registers a renderer provider under a unique extension ID.
     *
     * @param id       stable namespaced renderer ID
     * @param provider compiler of renderer configuration
     * @return this builder
     * @throws IllegalArgumentException if the renderer ID is reserved, invalid or already registered
     * @since 1.0.0
     */
    ViewelBuilder<P, I> renderer(String id, RendererProvider<P, I> provider);

    /**
     * Compiles a typed renderer declaration using the shared binder.
     *
     * @param id unique namespaced ID
     * @param type configuration class
     * @param provider compiler of the reusable plan
     * @param <T> configuration type
     * @return this builder
     * @throws IllegalArgumentException if the ID is invalid or already registered
     * @since 1.0.0
     */
    default <T> ViewelBuilder<P, I> renderer(String id, Class<T> type, Function<T, Renderer<P, I>> provider) {
        return renderer(id, TypeToken.get(type), provider);
    }

    /**
     * Compiles a typed renderer declaration using the shared binder.
     *
     * @param id unique namespaced ID
     * @param type exact configuration type
     * @param provider compiler of the reusable plan
     * @param <T> configuration type
     * @return this builder
     * @throws IllegalArgumentException if the ID is invalid or already registered
     * @since 1.0.0
     */
    default <T> ViewelBuilder<P, I> renderer(String id, TypeToken<T> type, Function<T, Renderer<P, I>> provider) {
        return renderer(id, gaml(), type, provider);
    }

    /**
     * Registers renderers supplied by the host.
     *
     * @param entries registrations keyed by ID
     * @return this builder
     * @throws IllegalArgumentException if an ID is invalid or already registered
     * @since 1.0.0
     */
    default ViewelBuilder<P, I> renderers(Map<String, ? extends RendererProvider<P, I>> entries) {
        entries.forEach(this::renderer);
        return this;
    }

    /**
     * Registers a named action used by YAML callback declarations.
     *
     * @param id       unique namespaced callback ID
     * @param callback compiled owner-thread action
     * @return this builder
     * @throws IllegalArgumentException if the ID is invalid or already registered
     * @since 1.0.0
     */
    ViewelBuilder<P, I> callback(String id, ViewAction<P> callback);

    /**
     * Registers callbacks supplied by the host.
     *
     * @param entries registrations keyed by ID
     * @return this builder
     * @throws IllegalArgumentException if an ID is invalid or already registered
     * @since 1.0.0
     */
    default ViewelBuilder<P, I> callbacks(Map<String, ? extends ViewAction<P>> entries) {
        entries.forEach(this::callback);
        return this;
    }

    /**
     * Registers a compiled template in the initial registry.
     *
     * @param id       view ID
     * @param template reusable view template
     * @return this builder
     * @throws IllegalArgumentException if the ID is already registered
     * @since 1.0.0
     */
    ViewelBuilder<P, I> view(String id, ViewTemplate<P, I> template);

    /**
     * Registers views supplied by the host.
     *
     * @param entries registrations keyed by ID
     * @return this builder
     * @throws IllegalArgumentException if a view ID is duplicated
     * @since 1.0.0
     */
    default ViewelBuilder<P, I> views(Map<String, ? extends ViewTemplate<P, I>> entries) {
        entries.forEach(this::view);
        return this;
    }

    /**
     * Samples host-owned values once per logical render on the owner thread, before computed values.
     *
     * @param provider sampler that adds or replaces render-context values
     * @return this builder
     * @since 1.0.0
     */
    ViewelBuilder<P, I> renderContext(BiFunction<P, Context, Context> provider);

    /**
     * Registers a namespaced pure easing function for Java and YAML declarations.
     *
     * @param id unique namespaced ID
     * @param easing unit-interval curve
     * @return this builder
     * @since 1.0.0
     */
    ViewelBuilder<P, I> easing(String id, AnimationTemplate.Easing easing);

    /**
     * Sets the callback for logical session transitions.
     *
     * @param listener owner-thread listener
     * @return this builder
     * @since 1.0.0
     */
    ViewelBuilder<P, I> lifecycle(ViewLifecycle<P> listener);

    /**
     * Adds a computed render-context entry.
     *
     * @param value computation and declared dependencies
     * @return this builder
     * @since 1.0.0
     */
    ViewelBuilder<P, I> computed(ComputedState.Value<?> value);

    /**
     * Creates the engine with the registered templates.
     *
     * @return the engine to close on shutdown
     * @since 1.0.0
     */
    Viewel<P, I> create();

    /**
     * Compiles the initial bundle alongside registered templates before starting platform services.
     * A later reload replaces the entire registry.
     *
     * @param bundle initial declarations
     * @return the engine to close on shutdown
     * @throws IllegalArgumentException for duplicate IDs or invalid declarations
     * @since 1.0.0
     */
    Viewel<P, I> create(ViewBundle bundle);
}
