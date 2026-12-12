/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

/**
 * Owner-thread session navigation, lifecycle and logical refresh.
 *
 * <p>A {@link ViewSession} shares state across frames and gives each frame its own local state.
 * Logical activity and refresh are independent of client screen ownership and visibility.</p>
 *
 * @since 1.0.0
 */
@NotNullByDefault
package io.github.toxicity188.viewel.session;

import org.jetbrains.annotations.NotNullByDefault;
