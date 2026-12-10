package io.github.toxicity188.viewel.demo;

import io.github.toxicity188.viewel.pack.BitmapFont;
import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;
import java.util.HashMap;

import static org.junit.jupiter.api.Assertions.assertEquals;

class JournalPortraitTest {
    @Test
    void eachRowAdvancesOneEighthOfTheFaceAndTheHatOverlaysTheSkin() {
        for (int size = 8; size <= 48; size += 8) {
            var rows = new HashMap<String, BitmapFont.Sprite>();
            JournalPortrait.masks(rows, size);
            for (int y = 0; y < 8; y++) {
                var mask = rows.get("portrait_row_" + y);
                assertEquals(size, mask.displayHeight());
                assertEquals(0xffffffff, mask.image().getRGB(0, y));
            }
        }
        var skin = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        skin.setRGB(8, 8, 0xff123456);
        skin.setRGB(9, 8, 0xffabcdef);
        skin.setRGB(40, 8, 0xff789abc);
        var pixels = JournalPortrait.render(skin, 48).children();
        assertEquals(0x789abc, pixels.get(0).color().value());
        assertEquals(0xabcdef, pixels.get(2).color().value());
    }
}
