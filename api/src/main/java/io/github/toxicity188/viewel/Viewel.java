/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel;

import io.github.toxicity188.gaml.Gaml;
import io.github.toxicity188.itemel.Itemel;
import io.github.toxicity188.lexel.Lexel;
import io.github.toxicity188.lexel.context.Context;
import io.github.toxicity188.viewel.definition.ViewBundle;
import io.github.toxicity188.viewel.definition.ViewDefinition;
import io.github.toxicity188.viewel.session.ViewSession;
import io.github.toxicity188.viewel.view.ViewTemplate;
import org.jetbrains.annotations.Unmodifiable;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Owner-thread engine with one active logical session per player.
 *
 * @param <P> platform player type
 * @param <I> platform item type
 * @since 1.0.0
 */
public interface Viewel<P, I> extends AutoCloseable {
    /**
     * Compiles a self-contained declaration with this engine's configured providers.
     *
     * @param definition source declaration
     * @return reusable template
     * @throws IllegalArgumentException if a declaration or provider configuration is invalid
     * @since 1.0.0
     */
    ViewTemplate<P, I> parse(ViewDefinition definition);

    /**
     * Reads the current engine registry.
     *
     * @return the current immutable registry snapshot
     * @since 1.0.0
     */
    @Unmodifiable
    Map<String, ViewTemplate<P, I>> registry();

    /**
     * Creates a lazy lookup. Each call to the supplier reads the current registry and throws
     * {@link IllegalArgumentException} for a missing ID. A returned template remains fixed.
     * Use {@link #open(Object, String)} to pin lookup and navigation to one registry.
     *
     * @param id view ID to resolve on demand
     * @return a lookup that follows successful reloads
     * @since 1.0.0
     */
    default Supplier<ViewTemplate<P, I>> reference(String id) {
        Objects.requireNonNull(id);
        return () -> {
            var template = registry().get(id);
            if (template == null) throw new IllegalArgumentException("Unknown view: " + id);
            return template;
        };
    }

    /**
     * Compiles and publishes a complete registry. A failure retains the old registry.
     * Active sessions keep their pinned registry.
     *
     * @param bundle candidate bundle
     * @since 1.0.0
     */
    void reload(ViewBundle bundle);

    /**
     * Compiles a registry from independent view declarations.
     *
     * @param definitions views by ID that do not require custom fragments or presets
     * @since 1.0.0
     */
    default void reload(Map<String, ViewDefinition> definitions) {
        reload(new ViewBundle(1, definitions, Map.of(), Map.of()));
    }

    /**
     * Opens a registered view, replacing the previous logical session after presentation succeeds.
     *
     * @param player  owner
     * @param id      registered view ID
     * @param context initial session values
     * @return the new logical session
     * @since 1.0.0
     */
    ViewSession<P> open(P player, String id, Context context);

    /**
     * Opens a registered view with empty initial session state.
     *
     * @param player session owner
     * @param id     registered view ID
     * @return the new session
     * @since 1.0.0
     */
    default ViewSession<P> open(P player, String id) {
        return open(player, id, Context.empty());
    }

    /**
     * Opens a compiled template directly. Navigation can still target the pinned registry.
     *
     * @param player  owner
     * @param view    compiled template
     * @param context initial session values
     * @return the new logical session
     * @since 1.0.0
     */
    ViewSession<P> open(P player, ViewTemplate<P, I> view, Context context);

    /**
     * Opens a compiled template with empty initial session state.
     *
     * @param player session owner
     * @param view   template to present
     * @return the new session
     * @since 1.0.0
     */
    default ViewSession<P> open(P player, ViewTemplate<P, I> view) {
        return open(player, view, Context.empty());
    }

    /**
     * Looks up a player's logical session.
     *
     * @param player session owner
     * @return the active logical session, or empty
     * @since 1.0.0
     */
    Optional<ViewSession<P>> session(P player);

    /**
     * Marks a watched key for logical reevaluation.
     *
     * @param player session owner
     * @param key    changed render-context key
     * @since 1.0.0
     */
    void invalidate(P player, String key);

    /**
     * Ends the logical session of the given player if present.
     *
     * @param player session owner
     * @since 1.0.0
     */
    default void close(P player) {
        session(player).ifPresent(ViewSession::close);
    }

    /**
     * Exposes the text engine supplied by the host.
     *
     * @return the text engine shared by this engine
     * @since 1.0.0
     */
    Lexel<P> lexel();

    /**
     * Returns the declaration binder used for compilation.
     *
     * @return the shared binder without engine-bound template adapters
     * @since 1.0.0
     */
    Gaml gaml();

    /**
     * Exposes the item engine supplied by the host.
     *
     * @return the item engine shared by this engine
     * @since 1.0.0
     */
    Itemel<P, I> itemel();

    /**
     * Releases this engine's sessions and platform resources. The host still owns the supplied engines.
     *
     * @since 1.0.0
     */
    @Override
    void close();
}
