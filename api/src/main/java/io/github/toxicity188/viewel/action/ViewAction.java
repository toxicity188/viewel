/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.action;

/**
 * Runs an action on the engine's owner thread after callback and input validation.
 * Do not retain the action context for asynchronous work.
 *
 * @param <P> player type
 * @since 1.0.0
 */
@FunctionalInterface
public interface ViewAction<P> {
    /**
     * Executes this action using the displayed snapshot and the live session.
     *
     * @param context action context for this invocation
     * @since 1.0.0
     */
    void execute(ActionContext<P> context);
}
