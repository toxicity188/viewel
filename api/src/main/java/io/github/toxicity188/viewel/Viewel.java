package io.github.toxicity188.viewel;

import io.github.toxicity188.itemel.Itemel;
import io.github.toxicity188.lexel.Lexel;
import io.github.toxicity188.lexel.context.Context;
import java.util.Optional;

/** Owner-thread engine with one active logical session per player. */
public interface Viewel<P,I> extends AutoCloseable {
    default ViewTemplate<P,I> parse(ViewDefinition definition) { return ViewelGaml.compile(lexel(), definition); }
    java.util.Map<String,ViewTemplate<P,I>> registry();
    void reload(java.util.Map<String,ViewDefinition> definitions);
    ViewSession<P> open(P player, String id, Context context);
    default ViewSession<P> open(P player, String id) { return open(player, id, Context.empty()); }
    Optional<ViewSession<P>> session(P player);
    void invalidate(P player, String key);
    default void close(P player) { session(player).ifPresent(ViewSession::close); }
    Lexel<P> lexel();
    Itemel<P,I> itemel();
    @Override void close();
}
