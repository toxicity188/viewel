/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.render;

/**
 * Compiles registered presentation settings into a reusable renderer.
 *
 * @param <P> player type
 * @param <I> item type
 * @since 1.0.0
 */
@FunctionalInterface
public interface RendererProvider<P, I> {
    /**
     * Validates renderer settings without opening a screen.
     *
     * @param settings settings for this renderer
     * @return reusable renderer plan
     * @throws IllegalArgumentException if settings are incompatible
     * @since 1.0.0
     */
    Renderer<P, I> compile(Presentation<P> settings);
}
