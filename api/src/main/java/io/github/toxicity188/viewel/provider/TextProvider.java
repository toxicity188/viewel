/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.provider;

import io.github.toxicity188.gaml.tree.YamlElement;
import io.github.toxicity188.lexel.ComponentTemplate;

/**
 * Compiles a detached provider payload once, using the host engines.
 *
 * @param <P> player type
 * @param <I> platform item type
 * @since 1.0.0
 */
@FunctionalInterface
public interface TextProvider<P, I> {
    /**
     * Compiles an extension text template once for a view declaration.
     *
     * @param payload detached provider-owned YAML payload with the dispatch field removed
     * @param context host engines and provider identifier
     * @return the reusable component template
     * @since 1.0.0
     */
    ComponentTemplate<P> compile(YamlElement payload, ViewCompileContext<P, I> context);
}
