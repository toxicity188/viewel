/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.action;

import io.github.toxicity188.viewel.animation.AnimationKey;
import io.github.toxicity188.viewel.animation.AnimationPlayback;

import java.util.Objects;

/**
 * Built-in control shared by YAML and Java buttons. An input-free control which changes
 * nothing can leave the displayed revision available for the next interaction.
 *
 * @param id animation identifier
 * @param operation requested transition
 * @param target seek offset, zero for other commands
 * @param <P> player type
 * @since 1.0.0
 */
public record AnimationAction<P>(
    String id,
    AnimationPlayback.Operation operation,
    long target
) implements ViewAction<P> {
    /**
     * Creates a control for a declared animation name.
     *
     * @param id animation identifier
     * @param operation requested transition
     * @param target seek offset, zero for other commands
     * @throws IllegalArgumentException if the offset is negative or nonzero for a non-seek operation
     * @since 1.0.0
     */
    public AnimationAction {
        Objects.requireNonNull(id);
        Objects.requireNonNull(operation);
        if (target < 0 || operation != AnimationPlayback.Operation.SEEK && target != 0) {
            throw new IllegalArgumentException("Invalid animation control offset");
        }
    }

    /**
     * Creates a control for a registered Java animation.
     *
     * @param key typed identifier
     * @param operation transition
     * @param target seek offset
     * @since 1.0.0
     */
    public AnimationAction(AnimationKey<?> key, AnimationPlayback.Operation operation, long target) {
        this(key.name(), operation, target);
    }

    @Override
    public void execute(ActionContext<P> context) {
        context.session().animation(id, operation, target);
    }
}
