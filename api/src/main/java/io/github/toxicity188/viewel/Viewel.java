package io.github.toxicity188.viewel;

import io.github.toxicity188.viewel.definition.ViewBundle;
import io.github.toxicity188.viewel.definition.ViewDefinition;
import io.github.toxicity188.viewel.session.ViewSession;
import io.github.toxicity188.viewel.view.ViewTemplate;

import io.github.toxicity188.itemel.Itemel;
import io.github.toxicity188.lexel.Lexel;
import io.github.toxicity188.lexel.context.Context;
import java.util.Optional;

/**
 * Owner-thread engine with one active logical session per player.
 *
 * @param <P> platform player type
 * @param <I> platform item type
 */
public interface Viewel<P,I> extends AutoCloseable {
    /**
     * Compiles a self-contained declaration with this engine's configured providers.
     *
     * @param definition source declaration
     * @return reusable template
     * @throws IllegalArgumentException if a declaration or provider configuration is invalid
     */
    ViewTemplate<P,I> parse(ViewDefinition definition);
    /** @return the current immutable registry snapshot */
    java.util.Map<String,ViewTemplate<P,I>> registry();
    /**
     * Compiles and publishes a complete registry. A failure retains the old registry.
     * Active sessions keep their pinned registry.
     *
     * @param bundle candidate bundle
     */
    void reload(ViewBundle bundle);
    default void reload(java.util.Map<String,ViewDefinition> definitions) { reload(new ViewBundle(1, definitions, java.util.Map.of(), java.util.Map.of())); }
    /**
     * Opens a registered view, replacing the previous logical session after presentation succeeds.
     *
     * @param player owner
     * @param id registered view ID
     * @param context initial session values
     * @return the new logical session
     */
    ViewSession<P> open(P player, String id, Context context);
    default ViewSession<P> open(P player, String id) { return open(player, id, Context.empty()); }
    /**
     * Opens a compiled template directly. Navigation can still target the pinned registry.
     *
     * @param player owner
     * @param view compiled template
     * @param context initial session values
     * @return the new logical session
     */
    ViewSession<P> open(P player, ViewTemplate<P,I> view, Context context);
    default ViewSession<P> open(P player, ViewTemplate<P,I> view) { return open(player, view, Context.empty()); }
    Optional<ViewSession<P>> session(P player);
    void invalidate(P player, String key);
    default void close(P player) { session(player).ifPresent(ViewSession::close); }
    Lexel<P> lexel();
    Itemel<P,I> itemel();
    @Override void close();
}
