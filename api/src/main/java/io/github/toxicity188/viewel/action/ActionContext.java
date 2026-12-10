package io.github.toxicity188.viewel.action;

import io.github.toxicity188.viewel.session.ViewSession;

import io.github.toxicity188.gaml.tree.YamlMapping;
import io.github.toxicity188.viewel.input.InputValues;
import io.github.toxicity188.lexel.context.Context;
import java.util.Objects;

/**
 * A displayed render snapshot and live owner-thread session. Arguments are privately copied.
 *
 * @param player player who activated the action
 * @param session live session for this invocation
 * @param displayed context used to render the displayed revision
 * @param inputs validated fields for this invocation
 * @param arguments detached callback arguments
 * @param <P> player type
 */
public record ActionContext<P>(P player, ViewSession<P> session, Context displayed, InputValues inputs, YamlMapping arguments) {
    public ActionContext {
        Objects.requireNonNull(player);
        Objects.requireNonNull(session);
        Objects.requireNonNull(displayed);
        Objects.requireNonNull(inputs);
        arguments = arguments.deepCopy();
    }
    /** @return a detached copy of the callback arguments */
    @Override public YamlMapping arguments() { return arguments.deepCopy(); }
}
