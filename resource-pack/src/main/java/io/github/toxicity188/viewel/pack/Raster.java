/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.pack;

import java.awt.image.BufferedImage;
import java.util.Objects;

/**
 * Immutable row-major ARGB pixels with the origin at the top left. Both axes are
 * limited to 64 cells (4096 pixels total). Factories snapshot caller-owned data.
 *
 * @since 1.0.0
 */
public final class Raster {
    private final int width;
    private final int height;
    private final int[] pixels;

    private Raster(int width, int height, int[] pixels) {
        this.width = width;
        this.height = height;
        this.pixels = pixels;
    }

    static void checkEdge(int edge) {
        if (edge < 1 || edge > 64) throw new IllegalArgumentException("Raster edge outside 1..64");
    }

    /**
     * Copies exactly width times height packed ARGB values, including alpha.
     *
     * @param width column count (1..64)
     * @param height row count (1..64)
     * @param pixels row-major packed ARGB values
     * @return an independent snapshot
     * @throws IllegalArgumentException for invalid dimensions or array length
     * @since 1.0.0
     */
    public static Raster argb(int width, int height, int[] pixels) {
        checkEdge(width);
        checkEdge(height);
        if (pixels.length != width * height) throw new IllegalArgumentException("Unexpected raster length");
        return new Raster(width, height, pixels.clone());
    }

    /**
     * Copies RGB values and treats every pixel as opaque.
     *
     * @param width column count (1..64)
     * @param height row count (1..64)
     * @param pixels row-major packed RGB values
     * @return an opaque snapshot
     * @throws IllegalArgumentException for invalid dimensions or array length
     * @since 1.0.0
     */
    public static Raster rgb(int width, int height, int[] pixels) {
        var result = argb(width, height, pixels);
        for (int i = 0; i < result.pixels.length; i++) {
            result.pixels[i] |= 0xff000000;
        }
        return result;
    }

    /**
     * Snapshots the image in the default sRGB color space.
     *
     * @param image bounded source image
     * @return a detached snapshot
     * @throws IllegalArgumentException for an edge outside 1..64
     * @since 1.0.0
     */
    public static Raster image(BufferedImage image) {
        int w = image.getWidth();
        int h = image.getHeight();
        checkEdge(w);
        checkEdge(h);
        return new Raster(w, h, image.getRGB(0, 0, w, h, null, 0, w));
    }

    /**
     * Returns the number of columns.
     *
     * @return column count
     * @since 1.0.0
     */
    public int width() {
        return width;
    }

    /**
     * Returns the number of rows.
     *
     * @return row count
     * @since 1.0.0
     */
    public int height() {
        return height;
    }

    /**
     * Returns a packed ARGB value. Coordinates must lie inside this raster.
     *
     * @param x zero-based column
     * @param y zero-based row
     * @return packed ARGB
     * @throws IndexOutOfBoundsException for a coordinate outside the raster
     * @since 1.0.0
     */
    public int pixel(int x, int y) {
        return pixels[Objects.checkIndex(y, height) * width + Objects.checkIndex(x, width)];
    }

    /**
     * Places the entire foreground inside this raster and returns a new source-over composite.
     *
     * @param foreground source pixels
     * @param x destination column
     * @param y destination row
     * @return a detached composite
     * @throws IndexOutOfBoundsException if the foreground would extend outside the destination
     * @since 1.0.0
     */
    public Raster overlay(Raster foreground, int x, int y) {
        Objects.checkFromIndexSize(x, foreground.width, width);
        Objects.checkFromIndexSize(y, foreground.height, height);
        int[] result = pixels.clone();
        for (int row = 0; row < foreground.height; row++) {
            for (int col = 0; col < foreground.width; col++) {
                int at = (y + row) * width + x + col;
                int src = foreground.pixel(col, row);
                int a = src >>> 24;
                if (a == 0) {
                    continue;
                }
                int dst = result[at];
                int back = (dst >>> 24) * (255 - a);
                int total = a * 255 + back;
                int color = ((total + 127) / 255) << 24;
                for (int shift = 0; shift <= 16; shift += 8) {
                    int channel = ((src >>> shift & 255) * a * 255 + (dst >>> shift & 255) * back + total / 2) / total;
                    color |= channel << shift;
                }
                result[at] = color;
            }
        }
        return new Raster(width, height, result);
    }
}
