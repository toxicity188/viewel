/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.pack;

import java.awt.image.BufferedImage;

/**
 * Tiles the interior and edges of a source sprite, retaining all four corners.
 *
 * @since 1.0.0
 */
public final class NineSlice {
    private NineSlice() {
    }

    /**
     * Tiles the stretchable parts of a source image and preserves the four corners.
     *
     * @param source source image
     * @param border corner size in pixels
     * @param width  target width
     * @param height target height
     * @return the tiled image
     * @throws IllegalArgumentException if the source or target cannot fit the border
     * @since 1.0.0
     */
    public static BufferedImage tile(BufferedImage source, int border, int width, int height) {
        if (border < 0 || border * 2L >= source.getWidth() || border * 2L >= source.getHeight()
            || width < 2L * border || height < 2L * border || width < 1 || height < 1 || width > 512 || height > 512) {
            throw new IllegalArgumentException("Invalid nine-slice dimensions");
        }
        var result = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                result.setRGB(x, y, source.getRGB(sample(x, width, source.getWidth(), border), sample(y, height, source.getHeight(), border)));
            }
        }
        return result;
    }

    private static int sample(int pos, int target, int source, int border) {
        if (pos < border) return pos;
        if (pos >= target - border) return source - (target - pos);
        return border + (pos - border) % (source - 2 * border);
    }
}
