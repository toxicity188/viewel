/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.pack;

import net.kyori.adventure.text.Component;

/**
 * Styled content with bounds in logical GUI pixels, relative to its top-left origin.
 * Implementations must report all visible ink and the actual final cursor displacement.
 *
 * @since 1.0.0
 */
public interface MeasuredComponent {
    /**
     * Returns the component of this drawing.
     *
     * @return immutable styled content
     * @since 1.0.0
     */
    Component component();

    /**
     * Returns the width of this drawing.
     *
     * @return nonnegative reserved width, including transparent cells
     * @since 1.0.0
     */
    int width();

    /**
     * Returns the height of this drawing.
     *
     * @return nonnegative reserved height
     * @since 1.0.0
     */
    int height();

    /**
     * Returns the advance of this drawing.
     *
     * @return signed horizontal displacement after painting
     * @since 1.0.0
     */
    int advance();
}
