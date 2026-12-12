/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

/**
 * Typed state scopes, computed state and asynchronous values.
 * {@link ViewState} stores values by typed key. {@link ComputedState} evaluates declared dependencies in order.
 *
 * <p>Use {@link StateKey} factories for common types and {@link ComputedState#of} for named dependencies.</p>
 *
 * @since 1.0.0
 */
package io.github.toxicity188.viewel.state;
