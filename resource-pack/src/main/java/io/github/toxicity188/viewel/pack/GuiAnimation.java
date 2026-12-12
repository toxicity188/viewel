/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.pack;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.object.ObjectContents;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * A client-clock GUI sprite animation and its Adventure rows. Rows use eight-pixel tiles.
 * The client controls the phase independently of server playback.
 *
 * @param pack PNG and animation metadata assets
 * @param rows immutable components in top-to-bottom order
 * @since 1.0.0
 */
public record GuiAnimation(
    ResourcePack pack,
    List<Component> rows
) {
    /**
     * Snapshots the component list.
     *
     * @param pack encoded assets
     * @param rows ordered tile rows
     * @since 1.0.0
     */
    public GuiAnimation {
        Objects.requireNonNull(pack);
        rows = List.copyOf(rows);
    }

    /**
     * Encodes equally sized frames as vertical strips, one per GUI tile.
     * Images are borrowed only during this call. Place each row on its own Canvas line.
     *
     * @param id resource prefix for generated tiles
     * @param frames 1 to 256 frames, dimensions divisible by eight, at most 1024 tiles per frame
     * @param ticks positive client ticks per frame
     * @return detached assets and renderable rows
     * @throws IOException if PNG encoding fails
     * @throws IllegalArgumentException for invalid dimensions, timing, paths or pack limits
     * @since 1.0.0
     */
    public static GuiAnimation compile(Key id, List<BufferedImage> frames, int ticks) throws IOException {
        if (frames.isEmpty() || frames.size() > 256 || ticks < 1) {
            throw new IllegalArgumentException("Invalid GUI animation timing or frame count");
        }
        int width = frames.getFirst().getWidth();
        int height = frames.getFirst().getHeight();
        if (width % 8 != 0 || height % 8 != 0 || (long) width * height > 65536
            || frames.stream().anyMatch(image -> image.getWidth() != width || image.getHeight() != height)) {
            throw new IllegalArgumentException("Invalid GUI animation dimensions");
        }
        var pack = ResourcePack.builder();
        var rows = new ArrayList<Component>();
        var metadata = ("{\"animation\":{\"frametime\":" + ticks + "}}").getBytes(StandardCharsets.UTF_8);
        var strip = new BufferedImage(8, frames.size() * 8, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < height; y += 8) {
            var row = Component.text();
            for (int x = 0; x < width; x += 8) {
                for (int i = 0; i < frames.size(); i++) {
                    strip.setRGB(0, i * 8, 8, 8, frames.get(i).getRGB(x, y, 8, 8, null, 0, 8), 0, 8);
                }
                // Key.key validates the tile suffix and the supplied resource ID.
                @SuppressWarnings("PatternValidation")
                var sprite = Key.key(id.namespace(), id.value() + "_" + y / 8 + "_" + x / 8);
                var path = "assets/" + id.namespace() + "/textures/gui/sprites/" + sprite.value() + ".png";
                var bytes = new ByteArrayOutputStream();
                ImageIO.write(strip, "png", bytes);
                pack.add(path, bytes.toByteArray()).add(path + ".mcmeta", metadata);
                row.append(Component.object(ObjectContents.sprite(Key.key("minecraft", "gui"), sprite)));
            }
            rows.add(row.build());
        }
        return new GuiAnimation(pack.build(), rows);
    }
}
