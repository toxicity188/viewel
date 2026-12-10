package io.github.toxicity188.viewel;

import io.github.toxicity188.gaml.tree.YamlMapping;
import io.github.toxicity188.lexel.context.Context;
import java.util.Objects;

/** A displayed render snapshot and live owner-thread session. Arguments are privately copied. */
public record ActionContext<P>(P player, ViewSession<P> session, Context displayed, YamlMapping arguments) {
    public ActionContext {
        Objects.requireNonNull(player);
        Objects.requireNonNull(session);
        Objects.requireNonNull(displayed);
        arguments = arguments.deepCopy();
    }
    @Override public YamlMapping arguments() { return arguments.deepCopy(); }
}
