/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.paper;

import io.github.toxicity188.viewel.pack.BitmapFont;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;

import static org.junit.jupiter.api.Assertions.*;

class CanvasBoundsTest {
    @Test
    void rejectsUnsupportedSizesAndInvalidAdvancesAfterRetry() {
        var fixed = new PaperCanvas.Icon(Component.text("fixed"), 24, 12, 25);
        assertNull(PaperCanvas.fitIcon(_ -> fixed, 16, 12, 0));
        assertNull(PaperCanvas.fitIcon(_ -> fixed, 28, 8, 0));
        assertNull(PaperCanvas.fitIcon(_ -> new PaperCanvas.Icon(Component.empty(), 4, 4, Integer.MAX_VALUE), 8, 8, 0));
        assertNull(PaperCanvas.fitIcon(_ -> fixed, 24, 12, 4));
        assertSame(fixed, PaperCanvas.fitIcon(_ -> fixed, 24, 12, 0));
        var fitted = PaperCanvas.fitIcon(h -> h == 12 ? fixed : new PaperCanvas.Icon(Component.empty(), 8, 4, 9), 16, 12, 4);
        assertNotNull(fitted);
        assertEquals(9, fitted.advance());
    }

    @Test
    void itemCountReservesSpaceAfterTheIconInk() {
        var shortAdvance = new PaperCanvas.Icon(Component.empty(), 12, 8, 8);
        assertNull(PaperCanvas.fitIcon(_ -> shortAdvance, 15, 8, 4));
        assertSame(shortAdvance, PaperCanvas.fitIcon(_ -> shortAdvance, 16, 8, 4));
    }

    @Test
    void builderUsesOneFontForSpritesAndSignedSpacing() throws Exception {
        var image = new BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(5, 0, -1);
        var result = BitmapFont.compiler("demo").sprite("icon", image, 8, 7).compile();
        var font = Key.key("demo", "journal");
        var builder = PaperCanvas.builder("revision", player -> false, font, result);
        var style = builder.build((item, height) -> new PaperCanvas.Icon(Component.empty(), 0, 0, 0));
        builder.theme("other");
        assertEquals("rpg", style.theme());
        var catalog = assertInstanceOf(PaperCanvas.SpriteCatalog.class, style.sprite());
        var icon = catalog.apply("icon");
        assertEquals(Component.text("\ue100").font(font), icon);
        assertEquals(7, style.iconAdvance().applyAsInt(icon));
        assertEquals(4.0, catalog.fontMetrics().advance(icon.append(style.space().apply(-3))));
    }
}
