/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.action;

import io.github.toxicity188.gaml.tree.YamlMapping;
import io.github.toxicity188.lexel.context.Context;
import io.github.toxicity188.viewel.input.InputValues;
import io.github.toxicity188.viewel.session.ViewSession;

import java.util.Objects;

/**
 * A displayed render snapshot and live owner-thread session. Arguments are privately copied.
 *
 * @param player    player who activated the action
 * @param session   live session for this invocation
 * @param displayed context used to render the displayed revision
 * @param inputs    validated fields for this invocation
 * @param arguments detached callback arguments
 * @param <P>       player type
 * @since 1.0.0
 */
public record ActionContext<P>(
    P player,
    ViewSession<P> session,
    Context displayed,
    InputValues inputs,
    YamlMapping arguments
) {
    /**
     * Creates an invocation context with privately copied callback arguments.
     *
     * @param player    session owner
     * @param inputs    ordered rendered fields
     * @param arguments detached callback or navigation arguments
     * @param session   the live session for this invocation
     * @param displayed the context of the displayed revision
     * @since 1.0.0
     */
    public ActionContext {
        Objects.requireNonNull(player);
        Objects.requireNonNull(session);
        Objects.requireNonNull(displayed);
        Objects.requireNonNull(inputs);
        arguments = arguments.deepCopy();
    }

    /**
     * Copies the arguments supplied to the callback.
     *
     * @return a detached copy of the callback arguments
     * @since 1.0.0
     */
    @Override
    public YamlMapping arguments() {
        return arguments.deepCopy();
    }
}
