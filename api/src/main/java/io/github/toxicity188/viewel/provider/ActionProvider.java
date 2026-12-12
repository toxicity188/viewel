/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.provider;

import io.github.toxicity188.gaml.tree.YamlElement;
import io.github.toxicity188.viewel.action.ViewAction;

/**
 * Compiles a detached provider payload once, using the host engines.
 *
 * @param <P> player type
 * @param <I> platform item type
 * @since 1.0.0
 */
@FunctionalInterface
public interface ActionProvider<P, I> {
    /**
     * Compiles an extension action once for a view declaration.
     *
     * @param payload detached provider-owned YAML payload with the dispatch field removed
     * @param context host engines and provider identifier
     * @return the compiled owner-thread action
     * @since 1.0.0
     */
    ViewAction<P> compile(YamlElement payload, ViewCompileContext<P, I> context);
}
