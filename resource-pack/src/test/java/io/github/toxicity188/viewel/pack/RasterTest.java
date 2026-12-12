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
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;

class RasterTest {
    @Test
    void maximumRasterKeepsFontColorsAndMetricsInsideStyledParent() throws IOException {
        int[] pixels = new int[64 * 64];
        pixels[0] = 0xff123456;
        pixels[pixels.length - 1] = 0xff654321;
        for (int scale : new int[]{1, 2, 15}) {
            var key = Key.key("test", "large");
            var font = RasterFont.compile(key, 64, scale, 0xe100);
            var value = font.render(Raster.argb(64, 64, pixels));
            assertEquals(64 * scale, value.width());
            assertEquals(value.width(), value.height());
            assertEquals(value.width(), value.advance());
            var parent = Component.text("label").font(Key.key("test", "parent"))
                .color(TextColor.color(0xff00ff)).shadowColor(ShadowColor.shadowColor(0xff112233));
            for (var d : TextDecoration.values()) {
                parent = parent.decorate(d);
            }
            var child = parent.append(value.component()).children().getFirst();
            assertEquals(key, child.font());
            for (var d : TextDecoration.values()) {
                assertEquals(TextDecoration.State.FALSE, child.decoration(d));
            }
            assertEquals(ShadowColor.none(), child.shadowColor());
            assertEquals(3, child.children().size());
            assertEquals(TextColor.color(0x123456), child.children().getFirst().color());
            assertEquals(TextColor.color(0x654321), child.children().get(1).color());
        }
    }

    @Test
    void inputsAreSnapshotsAndOverlayBlendsInsideBounds() {
        int[] input = {0x0000ff, 0x112233};
        var base = Raster.rgb(2, 1, input);
        input[0] = 0;
        var image = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(0, 0, 0x80ff0000);
        var patch = Raster.image(image);
        image.setRGB(0, 0, 0);
        assertEquals(0xff80007f, base.overlay(patch, 0, 0).pixel(0, 0));
        assertEquals(0xff0000ff, base.pixel(0, 0));
        assertThrows(IndexOutOfBoundsException.class, () -> base.overlay(patch, 2, 0));
        assertThrows(IndexOutOfBoundsException.class, () -> base.pixel(2, 0));
        assertThrows(IllegalArgumentException.class, () -> Raster.argb(65, 1, new int[65]));
        assertThrows(IllegalArgumentException.class, () -> Raster.argb(2, 2, new int[3]));
    }

    @Test
    void differentScalesAndCodepointRangesShareOneAtlas() throws IOException {
        var first = RasterFont.compile(Key.key("unit", "one"), 8, 1, 0xe100);
        var second = RasterFont.compile(Key.key("unit", "two"), 8, 6, 0xef00);
        var combined = first.catalog().pack().merged(second.catalog().pack().toMap(), ResourcePack.Collision.IDENTICAL);
        assertEquals(3, combined.size());
        assertTrue(combined.containsKey("assets/unit/textures/font/raster/rows_8.png"));
        var conflict = RasterFont.compile(Key.key("unit", "one"), 8, 3, 0xe100);
        assertThrows(IllegalArgumentException.class, () -> first.catalog().pack()
            .merged(conflict.catalog().pack().toMap(), ResourcePack.Collision.IDENTICAL));
    }

    @Test
    void runsShareStylesAndFinishAtRightEdge() throws IOException {
        var font = RasterFont.compile(Key.key("unit", "maps"), 3, 2, 0xe800);
        assertEquals(3, font.catalog().glyphs().size());
        assertEquals(2, font.catalog().pack().entries().size());
        var rendered = font.render(Raster.argb(5, 3, new int[]{
            0, -1, -1, 0, 0,
            0, 0, 0, 0, 0,
            -1, 0, 0, 0, 0
        }));
        var runs = rendered.component().children();
        assertEquals(3, runs.size());
        String first = font.catalog().glyphs().get("row_0").text();
        assertEquals(BitmapFont.space(2) + first + BitmapFont.space(-1) + first, ((TextComponent) runs.get(0)).content());
        assertEquals(BitmapFont.space(-7) + font.catalog().glyphs().get("row_2").text(), ((TextComponent) runs.get(1)).content());
        assertEquals(BitmapFont.space(7), ((TextComponent) runs.get(2)).content());
        assertEquals(10, rendered.width());
        assertEquals(6, rendered.height());
        assertEquals(10, rendered.advance());
        var empty = font.render(Raster.argb(4, 1, new int[4]));
        assertEquals(BitmapFont.space(8), ((TextComponent) empty.component().children().getFirst()).content());
        assertThrows(IllegalArgumentException.class, () -> font.render(Raster.rgb(1, 4, new int[4])));
    }
}
