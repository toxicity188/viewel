/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.session;

import io.github.toxicity188.lexel.context.Context;

import java.util.Objects;
import java.util.UUID;

/**
 * Detached data for a logical session's final notification.
 *
 * @param sessionId retired session identifier
 * @param reason    cause of termination
 * @param state     shallow snapshot of committed session state, excluding frame locals and computed values
 * @since 1.0.0
 */
public record CloseContext(
    UUID sessionId,
    ViewLifecycle.Reason reason,
    Context state
) {
    /**
     * Requires all three values. The caller owns the thread safety of values inside the snapshot.
     *
     * @param sessionId retired session identifier
     * @param reason    cause of termination
     * @param state     session snapshot
     * @since 1.0.0
     */
    public CloseContext {
        Objects.requireNonNull(sessionId);
        Objects.requireNonNull(reason);
        Objects.requireNonNull(state);
    }
}
