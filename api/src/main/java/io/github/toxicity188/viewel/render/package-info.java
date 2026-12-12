/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

/**
 * Presentation settings and the owner-thread renderer extension contracts.
 *
 * <p>A {@link Renderer.Request} carries the rendered content, accepted drafts, pack capability,
 * and a guarded submission callback for one revision. A {@link Renderer.OwnedHandle} enables
 * in-place updates while the renderer can verify ownership of the platform screen.</p>
 *
 * @since 1.0.0
 */
package io.github.toxicity188.viewel.render;
