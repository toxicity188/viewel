/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

import io.github.toxicity188.viewel.pack.Raster;
import io.github.toxicity188.viewel.pack.RasterFont;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;

import java.nio.charset.StandardCharsets;

/** Standalone render and serialization timing probe. JSON sizes exclude transport framing and compression. */
class RasterCosts {
    private static volatile RasterFont.Rendered sink;

    private static volatile String json;

    public static void main(String[] args) throws Exception {
        System.out.println("edge,pattern,row_glyphs,children,json_bytes,mean_render_ns,mean_serialize_ns");
        for (int size : new int[]{8, 16, 32, 64}) {
            var font = RasterFont.compile(Key.key("test", "map"), size, 1, 0xe100);
            for (String pattern : new String[]{"empty", "solid", "checker"}) {
                int[] pixels = new int[size * size];
                for (int i = 0; i < pixels.length; i++) {
                    pixels[i] = switch (pattern) {
                        case "empty" -> 0;
                        case "solid" -> -1;
                        default -> (i % size + i / size) % 2 == 0 ? 0xffff0000 : 0xff00ff00;
                    };
                }
                var raster = Raster.argb(size, size, pixels);
                for (int i = 0; i < 250; i++) {
                    sink = font.render(raster);
                }
                long start = System.nanoTime();
                for (int i = 0; i < 1000; i++) {
                    sink = font.render(raster);
                }
                long elapsed = System.nanoTime() - start;
                var serializer = GsonComponentSerializer.gson();
                for (int i = 0; i < 50; i++) {
                    json = serializer.serialize(sink.component());
                }
                long jsonStart = System.nanoTime();
                for (int i = 0; i < 250; i++) {
                    json = serializer.serialize(sink.component());
                }
                long jsonElapsed = System.nanoTime() - jsonStart;
                int bytes = json.getBytes(StandardCharsets.UTF_8).length;
                System.out.printf("%d,%s,%d,%d,%d,%d,%d%n", size, pattern, font.catalog().glyphs().size(),
                    sink.component().children().size(), bytes, elapsed / 1000, jsonElapsed / 250);
            }
        }
    }
}
