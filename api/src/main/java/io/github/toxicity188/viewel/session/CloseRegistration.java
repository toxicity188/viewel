/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.session;

/**
 * A cancellable logical session close callback.
 *
 * @since 1.0.0
 */
@FunctionalInterface
public interface CloseRegistration extends AutoCloseable {
    /**
     * Unregisters this callback. Repeated calls and calls after termination has claimed it have no effect.
     * May be called from any thread.
     *
     * @since 1.0.0
     */
    @Override
    void close();
}
