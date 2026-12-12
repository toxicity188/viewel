/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.demo;

import io.github.toxicity188.viewel.pack.BitmapFont;
import io.github.toxicity188.viewel.pack.GuiAnimation;
import io.github.toxicity188.viewel.pack.ResourcePack;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Artwork for the playback fixture and the forge's client-side highlights. */
final class JournalPlayback {
    private static final List<String> ICONS = List.of("gem", "timer", "armor", "attack", "book", "health", "head", "gem");

    static void compile(Map<String, BitmapFont.Sprite> sprites, ResourcePack.Builder pack, Map<String, Component> symbols) throws IOException {
        var icons = new ArrayList<BufferedImage>();
        var bars = new ArrayList<BufferedImage>();
        for (var id : ICONS) {
            var icon = new BufferedImage(40, 40, BufferedImage.TYPE_INT_ARGB);
            var graphics = icon.createGraphics();
            try {
                graphics.drawImage(sprites.get(id).image(), 0, 0, 40, 40, null);
            } finally {
                graphics.dispose();
            }
            icons.add(icon);
            var bar = new BufferedImage(184, 8, BufferedImage.TYPE_INT_ARGB);
            for (int x = 0; x < 184; x++) {
                for (int y = 0; y < 8; y++) {
                    bar.setRGB(x, y, x < icons.size() * 23 ? 0xff70c9a7 : 0xff3c332e);
                }
            }
            bars.add(bar);
        }
        var frames = GuiAnimation.compile(Key.key("viewel", "journal/frame_strip"), icons, 10);
        var time = GuiAnimation.compile(Key.key("viewel", "journal/time_strip"), bars, 10);
        pack.merge(frames.pack()).merge(time.pack());
        for (int row = 0; row < frames.rows().size(); row++) {
            symbols.put("frame_strip_" + row, frames.rows().get(row));
        }
        symbols.put("time_strip", time.rows().getFirst());
        for (var effect : List.of("forging", "success", "failure")) {
            int color = switch (effect) {
                case "success" -> 0xff80dbab;
                case "failure" -> 0xffec7770;
                default -> 0xffffca65;
            };
            var sparks = new ArrayList<BufferedImage>();
            for (int frame = 0; frame < 8; frame++) {
                var image = new BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB);
                int radius = Math.min(frame, 7 - frame);
                for (int i = -radius; i <= radius; i++) {
                    image.setRGB(4 + i, 4, color);
                    image.setRGB(4, 4 + i, color);
                }
                sparks.add(image);
            }
            // Key.key validates the selected effect ID.
            @SuppressWarnings("PatternValidation")
            var animation = GuiAnimation.compile(Key.key("viewel", "journal/" + effect), sparks, 2);
            pack.merge(animation.pack());
            symbols.put(effect, animation.rows().getFirst());
        }
    }
}
