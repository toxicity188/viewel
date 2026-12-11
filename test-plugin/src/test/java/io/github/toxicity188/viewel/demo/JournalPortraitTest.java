package io.github.toxicity188.viewel.demo;

import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;

import static org.junit.jupiter.api.Assertions.assertEquals;

class JournalPortraitTest {
    @Test
    void hatOverlaysTheFace() {
        var skin = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        skin.setRGB(8, 8, 0xff123456);
        skin.setRGB(9, 8, 0xffabcdef);
        skin.setRGB(40, 8, 0xff789abc);
        var pixels = JournalPortrait.face(skin);
        assertEquals(0xff789abc, pixels.pixel(0, 0));
        assertEquals(0xffabcdef, pixels.pixel(1, 0));
    }
}
