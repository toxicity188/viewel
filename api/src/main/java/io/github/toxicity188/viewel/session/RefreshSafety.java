/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.session;

/**
 * Limits automatic presentation independently of logical evaluation.
 *
 * @since 1.0.0
 */
public enum RefreshSafety {
    /**
     * Only update a screen with verified ownership.
     *
     * @since 1.0.0
     */
    OWNED_ONLY,
    /**
     * Also allow full, input-free Native and Canvas Dialog sends. A send can reopen
     * a dismissed Dialog or replace another screen because ownership is unknown.
     *
     * @since 1.0.0
     */
    ALLOW_REOPEN
}
