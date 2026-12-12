/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.pack;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FontMetricsTest {
    @Test
    void bitmapUsesRightEdgeAndUnihexKeepsHalfPixelBoldOffset() throws Exception {
        var png = new ByteArrayOutputStream();
        var image = new BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(5, 1, 0xffffffff);
        ImageIO.write(image, "PNG", png);
        var hex = new ByteArrayOutputStream();
        try (var zip = new ZipOutputStream(hex)) {
            zip.putNextEntry(new ZipEntry("test.hex"));
            zip.write(("0042:" + "38".repeat(16) + "\n0043:" + "38".repeat(16) + "\n")
                .getBytes(StandardCharsets.US_ASCII));
        }
        var key = Key.key("example", "mixed");
        var metrics = FontReader.compile(FontMetrics.vanilla26_4(), key, new StringReader("""
            {"providers":[{"type":"bitmap","file":"example:a.png","height":4,"chars":["A"]},
            {"type":"unihex","hex_file":"example:g.zip","size_overrides":[{"from":"C","to":"C","left":0,"right":7}]}]}
            """), path -> new ByteArrayInputStream(path.endsWith(".png") ? png.toByteArray() : hex.toByteArray()));
        assertEquals(new FontMetrics.Glyph(4, 1), metrics.glyph(key, 'A'));
        assertEquals(new FontMetrics.Glyph(2, .5f), metrics.glyph(key, 'B'));
        assertEquals(new FontMetrics.Glyph(5, .5f), metrics.glyph(key, 'C'));
        assertEquals(2, metrics.lines(Component.text("AB\nC").font(key), 10, 2).size());
    }

    @Test
    void resolvesSignedAdvancesAndInheritedStyles() throws Exception {
        var key = Key.key("test", "font");
        var metrics = FontReader.compile(FontMetrics.vanilla26_4(), key, new StringReader("""
            {"providers":[{"type":"space","advances":{"𠀀":-3.5}},{"type":"reference","id":"minecraft:default"}]}
            """), path -> {
                throw new AssertionError(path);
            });
        var mixed = Component.text("𠀀").font(key).decorate(TextDecoration.BOLD, TextDecoration.ITALIC)
            .append(Component.text("A").decoration(TextDecoration.BOLD, false));
        assertEquals(3.5f, metrics.advance(mixed));
        assertEquals(48, metrics.advance(Component.text("Wi한日中★𠀀")) - 4 + metrics.advance(Component.text("|")));
        var replacement = metrics.withFont(key, Map.of());
        assertNotEquals(metrics.advance(mixed), replacement.advance(mixed));
        assertTrue(metrics.advance(metrics.ellipsize(Component.text("ABCDE"), 19)) <= 19);
    }
}
