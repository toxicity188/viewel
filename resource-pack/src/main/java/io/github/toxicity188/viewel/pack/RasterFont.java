/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.pack;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.Style;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.TreeMap;

/**
 * Immutable font for dynamic rasters. Compile once for a maximum row count and
 * pixel size. All widths and shorter rasters share its row glyphs and one atlas.
 *
 * @since 1.0.0
 */
public final class RasterFont {
    private static final int MAX_EDGE = 64;
    private static final int MIN_COLOR_BYTES = 26; // {"color":"red","text":""} and a comma

    private final Style style;
    private final BitmapFont.Result catalog;
    private final String[] rows;
    private final String[] repeats;
    private final String[] moves = new String[MAX_EDGE * 2];
    private final int scale;

    private RasterFont(Key font, BitmapFont.Result catalog, int height, int scale) {
        style = Style.style().font(font).decoration(TextDecoration.BOLD, false)
            .decoration(TextDecoration.ITALIC, false)
            .decoration(TextDecoration.UNDERLINED, false)
            .decoration(TextDecoration.STRIKETHROUGH, false)
            .decoration(TextDecoration.OBFUSCATED, false)
            .shadowColor(ShadowColor.none()).build();
        this.catalog = catalog;
        this.scale = scale;
        rows = new String[height];
        repeats = new String[height];
        // After a row glyph the cursor is one pixel past the next cell.
        for (int gap = -MAX_EDGE; gap < MAX_EDGE; gap++) {
            moves[gap + MAX_EDGE] = BitmapFont.space(gap * scale - 1);
        }
        for (int y = 0; y < height; y++) {
            rows[y] = catalog.glyphs().get("row_" + y).text();
            repeats[y] = moves[MAX_EDGE] + rows[y];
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
        return new Rendered(paint(raster, true), width, raster.height() * scale, width);
    }

    private static final class Run {
        private final int rgb;
        private final int start;
        private final StringBuilder glyphs = new StringBuilder();
        private int end;

        private Run(int rgb, int start) {
            this.rgb = rgb;
            this.start = start;
        }
    }

    private Component paint(Raster raster, boolean group) {
        var colors = group ? new LinkedHashMap<Integer, Run>() : null;
        var text = Component.text().style(style);
        var glyphs = group ? null : new StringBuilder();
        int color = -1;
        int cursor = 0;
        int mergedRuns = 0;
        int orderedLength = 0;
        Run run = null;
        for (int y = 0; y < raster.height(); y++) {
            for (int x = 0; x < raster.width();) {
                int pixel = raster.pixel(x, y);
                int start = x++;
                if ((pixel >>> 24) == 0) continue;
                int rgb = pixel & 0xffffff;
                while (x < raster.width()) {
                    int next = raster.pixel(x, y);
                    if ((next >>> 24) == 0 || (next & 0xffffff) != rgb) break;
                    x++;
                }

                String movement = move(start, cursor);
                if (group) orderedLength += movement.length() + 2 * (x - start) - 1;
                if (rgb != color) {
                    if (colors != null) {
                        run = colors.get(rgb);
                        if (run == null) {
                            // Stop building a palette when almost every run introduces a new color.
                            if (colors.size() >= 16 && mergedRuns * 16 < colors.size()) return paint(raster, false);
                            run = new Run(rgb, start);
                            colors.put(rgb, run);
                            movement = "";
                        } else {
                            mergedRuns++;
                            movement = move(start, run.end);
                        }
                        glyphs = run.glyphs;
                    } else if (color != -1) {
                        append(text, color, glyphs);
                        glyphs.setLength(0);
                    }
                    color = rgb;
                }
                glyphs.append(movement).append(rows[y]);
                if (x - start > 1) glyphs.repeat(repeats[y], x - start - 1);
                if (run != null) run.end = x;
                cursor = x;
            }
        }
        if (color == -1) return text.content(BitmapFont.space(raster.width() * scale)).build();
        if (colors == null) {
            glyphs.append(move(raster.width(), cursor));
            append(text, color, glyphs);
        } else {
            orderedLength += move(raster.width(), cursor).length();
            cursor = 0;
            int groupedLength = 0;
            for (var ink : colors.values()) {
                ink.glyphs.insert(0, move(ink.start, cursor));
                groupedLength += ink.glyphs.length();
                cursor = ink.end;
            }
            var tail = move(raster.width(), cursor);
            // Every private-use glyph occupies three UTF-8 bytes.
            int extraBytes = 3 * (groupedLength + tail.length() - orderedLength);
            if (extraBytes > mergedRuns * MIN_COLOR_BYTES) return paint(raster, false);
            colors.lastEntry().getValue().glyphs.append(tail);
            for (var ink : colors.values()) {
                append(text, ink.rgb, ink.glyphs);
            }
        }
        return text.build();
    }

    private String move(int start, int cursor) {
        if (cursor == 0) return start == 0 ? "" : BitmapFont.space(start * scale);
        return moves[start - cursor + MAX_EDGE];
    }

    private static void append(TextComponent.Builder text, int rgb, StringBuilder glyphs) {
        if (text.content().isEmpty()) {
            text.content(glyphs.toString()).color(TextColor.color(rgb));
        } else {
            text.append(Component.text(glyphs.toString(), TextColor.color(rgb)));
        }
    }
}
