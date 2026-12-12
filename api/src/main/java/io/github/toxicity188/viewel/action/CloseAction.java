/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.action;

/**
 * Closes the logical session after a guarded user action. The renderer can also dismiss its screen.
 *
 * @param <P> player type
 * @since 1.0.0
 */
public record CloseAction<P>() implements ViewAction<P> {
    @Override
    public void execute(ActionContext<P> context) {
        context.session().close();
    }
}
