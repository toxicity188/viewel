/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.session;

import org.jetbrains.annotations.Nullable;

/**
 * Logical owner-thread counters. Counts do not establish client screen visibility.
 *
 * @param invalidations number of invalidation requests
 * @param renders       number of completed logical evaluations
 * @param sends         number of presentation sends
 * @param revision      callback generation or resource-pack revision
 * @param active        whether the session is logically active
 * @param suspended     whether an external input temporarily suspends the session
 * @param lastError     last recorded error type, or null
 * @since 1.0.0
 */
public record SessionDiagnostics(
    long invalidations,
    long renders,
    long sends,
    long revision,
    boolean active,
    boolean suspended,
    @Nullable String lastError
) {
}
