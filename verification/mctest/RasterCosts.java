/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

import io.github.toxicity188.viewel.pack.BaselineRasterFont;
import io.github.toxicity188.viewel.pack.BitmapFont;
import io.github.toxicity188.viewel.pack.OrderedRasterFont;
import io.github.toxicity188.viewel.pack.Raster;
import io.github.toxicity188.viewel.pack.RasterFont;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;

import javax.imageio.ImageIO;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Locale;
import java.util.Random;
import java.util.function.Supplier;

/** Run with raster-costs.ps1, which compiles the two reference fonts alongside the production font. */
class RasterCosts {
    private static final GsonComponentSerializer SERIALIZER = GsonComponentSerializer.gson();
    private static final Key JOURNAL = Key.key("test", "journal");
    private static final Component SPRITE = Component.text("\ue800").font(JOURNAL);
    private static final Component KERN = Component.text(BitmapFont.space(-1)).font(JOURNAL);
    private static volatile Component sink;
    private static volatile String json;

    public static void main(String[] args) throws Exception {
        var image = ImageIO.read(new File("test-plugin/src/main/resources/journal/gem.png"));
        System.out.println("edge,pattern,variant,mode,nodes,glyphs,space_glyphs,json_bytes,render_ns,serialize_ns,total_ns,"
            + "nodes_saved_pct,json_bytes_saved_pct,total_ns_saved_pct");
        // Exercise all paths before measuring even the smallest inputs.
        boolean warmup = true;
        for (int size : new int[]{16, 8, 16, 32, 64}) {
            var key = Key.key("test", "map");
            var baseline = BaselineRasterFont.compile(key, size, 1, 0xe100);
            var ordered = OrderedRasterFont.compile(key, size, 1, 0xe100);
            var font = RasterFont.compile(key, size, 1, 0xe100);
            for (String pattern : new String[]{"empty", "solid", "checker", "random", "gem"}) {
                var random = new Random(188);
                int[] pixels = new int[size * size];
                for (int i = 0; i < pixels.length; i++) {
                    int x = i % size;
                    int y = i / size;
                    pixels[i] = switch (pattern) {
                        case "empty" -> 0;
                        case "solid" -> -1;
                        case "checker" -> (x + y) % 2 == 0 ? 0xffff0000 : 0xff00ff00;
                        case "random" -> 0xff000000 | random.nextInt(1 << 24);
                        default -> image.getRGB(x * image.getWidth() / size, y * image.getHeight() / size);
                    };
                }
                var raster = Raster.argb(size, size, pixels);
                Supplier<Component> before = () -> baseline.render(raster).component();
                Supplier<Component> after = () -> font.render(raster).component();
                compare(
                    size,
                    pattern,
                    warmup,
                    new Sample("baseline", "raw", before),
                    new Sample("baseline", "compact", () -> before.get().compact()),
                    new Sample("ordered", "raw", () -> ordered.render(raster).component()),
                    new Sample("selected", "raw", after),
                    new Sample("selected", "compact", () -> after.get().compact())
                );
                if (warmup || size == 32) {
                    compare(
                        size,
                        pattern,
                        warmup,
                        new Sample("baseline", "page", () -> page(before.get(), false)),
                        new Sample("selected", "page", () -> page(after.get(), false)),
                        new Sample("selected", "early", () -> page(after.get().compact(), false)),
                        new Sample("selected", "final", () -> page(after.get(), false).compact()),
                        new Sample("selected", "strip", () -> page(after.get(), true))
                    );
                }
            }
            warmup = false;
        }
    }

    // A fixed scene fragment with cached glyphs, two tiled strips, styled text and an action.
    private static Component page(Component raster, boolean compactStrips) {
        var page = Component.text().shadowColor(ShadowColor.none()).append(SPRITE).append(KERN).append(raster);
        for (int row = 0; row < 2; row++) {
            var tile = Component.text();
            for (int i = 0; i < 8; i++) {
                tile.append(SPRITE).append(KERN);
            }
            var strip = Component.text().append(tile.build());
            if (row == 1) {
                strip.append(Component.text("Move").append(Component.text(" player")));
            }
            var button = strip.clickEvent(ClickEvent.runCommand("/move")).hoverEvent(Component.text("Move player")).build();
            page.append(Component.newline()).append(compactStrips ? button.compact() : button);
        }
        return page.build();
    }

    private record Sample(String variant, String mode, Supplier<Component> render) {}

    private static void compare(int edge, String pattern, boolean warmup, Sample... samples) {
        int n = samples.length;
        long[][] rendering = new long[n][n];
        long[][] serialization = new long[n][n];
        for (var sample : samples) {
            for (int i = 0; i < 250; i++) {
                sink = sample.render.get();
            }
            for (int i = 0; i < 50; i++) {
                json = SERIALIZER.serialize(sink);
            }
        }
        // Rotate the starting variant so each takes every position once.
        for (int round = 0; round < n; round++) {
            for (int i = 0; i < n; i++) {
                int index = (round + i) % n;
                var render = samples[index].render;
                long start = System.nanoTime();
                for (int j = 0; j < 1000; j++) {
                    sink = render.get();
                }
                rendering[index][round] = (System.nanoTime() - start) / 1000;
                start = System.nanoTime();
                for (int j = 0; j < 250; j++) {
                    json = SERIALIZER.serialize(sink);
                }
                serialization[index][round] = (System.nanoTime() - start) / 250;
            }
        }
        if (warmup) return;
        int baselineNodes = 0;
        int baselineBytes = 0;
        long baselineTime = 0;
        for (int i = 0; i < n; i++) {
            var sample = samples[i];
            var value = sample.render.get();
            int[] counts = new int[3];
            count(value, counts);
            int bytes = SERIALIZER.serialize(value).getBytes(StandardCharsets.UTF_8).length;
            Arrays.sort(rendering[i]);
            Arrays.sort(serialization[i]);
            long render = rendering[i][n / 2];
            long serialize = serialization[i][n / 2];
            long total = render + serialize;
            if (i == 0) {
                baselineNodes = counts[0];
                baselineBytes = bytes;
                baselineTime = total;
            }
            System.out.printf(
                Locale.ROOT,
                "%d,%s,%s,%s,%d,%d,%d,%d,%d,%d,%d,%.3f,%.3f,%.3f%n",
                edge,
                pattern,
                sample.variant,
                sample.mode,
                counts[0],
                counts[1],
                counts[2],
                bytes,
                render,
                serialize,
                total,
                100.0 * (baselineNodes - counts[0]) / baselineNodes,
                100.0 * (baselineBytes - bytes) / baselineBytes,
                100.0 * (baselineTime - total) / baselineTime
            );
        }
    }

    private static void count(Component component, int[] counts) {
        counts[0]++;
        // The fixture's hover text is a serialized leaf, outside the visible line.
        if (component.hoverEvent() != null) counts[0]++;
        if (component instanceof TextComponent text) {
            text.content().codePoints().forEach(c -> {
                if (c != '\n') counts[1]++;
                if (c >= 0xe000 && c <= 0xe009 || c >= 0xe010 && c <= 0xe019) counts[2]++;
            });
        }
        component.children().forEach(child -> count(child, counts));
    }
}
