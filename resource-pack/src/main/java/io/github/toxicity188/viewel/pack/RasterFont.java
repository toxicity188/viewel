/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.pack;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.TreeMap;

/**
 * Immutable font for dynamic rasters. Compile once for a maximum row count and
 * pixel size. All widths and shorter rasters share its row glyphs and one atlas.
 *
 * @since 1.0.0
 */
public final class RasterFont {
    private static final String KERN = BitmapFont.space(-1);

    private final Key font;
    private final BitmapFont.Result catalog;
    private final String[] rows;
    private final int scale;

    private RasterFont(Key font, BitmapFont.Result catalog, int height, int scale) {
        this.font = font;
        this.catalog = catalog;
        this.scale = scale;
        rows = new String[height];
        for (int y = 0; y < height; y++) {
            rows[y] = catalog.glyphs().get("row_" + y).text();
        }
    }

    /**
     * Creates an independent named font with one atlas. The namespace and font name use
     * lowercase letters, digits and underscores. Height is 1..64, scale is 1..15,
     * and the caller reserves a contiguous range of private-use characters for this font.
     *
     * @param font host-owned font key
     * @param height maximum row count
     * @param scale logical pixels per cell edge
     * @param firstCodepoint first reserved row character
     * @return compiled immutable font
     * @throws IOException if atlas encoding fails
     * @throws IllegalArgumentException for invalid keys, dimensions or glyph range
     * @since 1.0.0
     */
    public static RasterFont compile(Key font, int height, int scale, int firstCodepoint) throws IOException {
        Raster.checkEdge(height);
        if (!font.value().matches("[a-z0-9_]+") || scale < 1 || scale > 15 ||
            firstCodepoint < 0xe100 || firstCodepoint > 0xf900 - height) {
            throw new IllegalArgumentException("Invalid raster font metrics or glyph range");
        }
        var masks = new TreeMap<String, BitmapFont.Sprite>();
        int display = height * scale;
        int ascent = Math.min(display, 7);
        for (int y = 0; y < height; y++) {
            var mask = new BufferedImage(1, height, BufferedImage.TYPE_INT_ARGB);
            mask.setRGB(0, y, 0xffffffff);
            masks.put("row_" + y, new BitmapFont.Sprite(firstCodepoint + y, mask, display, ascent));
        }
        String texture = "raster/rows_" + height;
        var catalog = BitmapFont.compile(font.namespace(), font.value(), texture, masks, display, ascent);
        return new RasterFont(font, catalog, height, scale);
    }

    /**
     * Returns immutable entries and row glyph metrics to contribute to the host pack.
     *
     * @return compiled assets and metrics
     * @since 1.0.0
     */
    public BitmapFont.Result catalog() {
        return catalog;
    }

    /**
     * A component and its reserved logical rectangle, including transparent cells.
     *
     * @param component styled content
     * @param width reserved width in logical pixels
     * @param height reserved height in logical pixels
     * @param advance final horizontal cursor displacement
     * @since 1.0.0
     */
    public record Rendered(
        Component component,
        int width,
        int height,
        int advance
    ) implements MeasuredComponent {}

    /**
     * Paints from the top left and leaves the cursor at the right edge even for an empty
     * raster. Alpha zero skips ink. Other alpha values use opaque RGB, so composite
     * translucent overlays onto their background before rendering. Height must fit the font.
     *
     * @param raster immutable pixels
     * @return styled content with logical dimensions and advance
     * @throws IllegalArgumentException if the raster exceeds the compiled row count
     * @since 1.0.0
     */
    public Rendered render(Raster raster) {
        if (raster.height() > rows.length) throw new IllegalArgumentException("Raster exceeds font height");
        int width = raster.width() * scale;
        var text = Component.text().font(font).decoration(TextDecoration.BOLD, false)
            .decoration(TextDecoration.ITALIC, false)
            .decoration(TextDecoration.UNDERLINED, false)
            .decoration(TextDecoration.STRIKETHROUGH, false)
            .decoration(TextDecoration.OBFUSCATED, false)
            .shadowColor(ShadowColor.none());
        int cursor = 0;
        for (int y = 0; y < raster.height(); y++) {
            int x = 0;
            while (x < raster.width()) {
                int pixel = raster.pixel(x, y);
                if ((pixel >>> 24) == 0) {
                    x++;
                    continue;
                }
                int start = x++;
                int rgb = pixel & 0xffffff;
                while (x < raster.width()) {
                    int next = raster.pixel(x, y);
                    if ((next >>> 24) == 0 || (next & 0xffffff) != rgb) {
                        break;
                    }
                    x++;
                }
                int delta = start * scale - cursor;
                String movement = delta == -1 ? KERN : BitmapFont.space(delta);
                String run = movement + (rows[y] + KERN).repeat(x - start - 1) + rows[y];
                text.append(Component.text(run, TextColor.color(rgb)));
                cursor = x * scale + 1;
            }
        }
        if (cursor != width) {
            text.append(Component.text(BitmapFont.space(width - cursor)));
        }
        return new Rendered(text.build(), width, raster.height() * scale, width);
    }
}
