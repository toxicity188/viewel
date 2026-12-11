package io.github.toxicity188.viewel.demo;

import io.github.toxicity188.viewel.pack.BitmapFont;
import io.github.toxicity188.viewel.pack.PackEntry;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.object.ObjectContents;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/** Eight client-ticked GUI atlas frames. Each text object displays one eight-pixel tile. */
final class JournalPlayback {
    private static final List<String> ICONS = List.of("gem", "timer", "armor", "attack", "book", "health", "head", "gem");
    private static final byte[] METADATA = "{\"animation\":{\"frametime\":10}}".getBytes(StandardCharsets.UTF_8);

    static void compile(Map<String, BitmapFont.Sprite> sprites, List<PackEntry> entries, Map<String, Component> symbols) throws IOException {
        for (int row = 0; row < 5; row++) {
            addRow("frame_strip_" + row, 5, row, sprites, entries, symbols);
        }
        addRow("time_strip", 23, -1, sprites, entries, symbols);
    }

    private static void addRow(
        String name,
        int columns,
        int row,
        Map<String, BitmapFont.Sprite> sprites,
        List<PackEntry> entries,
        Map<String, Component> symbols
    ) throws IOException {
        var strip = Component.text();
        for (int column = 0; column < columns; column++) {
            var tile = new BufferedImage(8, 64, BufferedImage.TYPE_INT_ARGB);
            for (int frame = 0; frame < 8; frame++) {
                var source = sprites.get(ICONS.get(frame)).image();
                for (int y = 0; y < 8; y++) {
                    for (int x = 0; x < 8; x++) {
                        int px = column * 8 + x;
                        int color = row < 0 ? (px < (frame + 1) * 23 ? 0xff70c9a7 : 0xff3c332e)
                            : source.getRGB(px * source.getWidth() / 40, (row * 8 + y) * source.getHeight() / 40);
                        tile.setRGB(x, frame * 8 + y, color);
                    }
                }
            }
            String id = "journal/" + name + "_" + column;
            String path = "assets/viewel/textures/gui/sprites/" + id + ".png";
            var bytes = new ByteArrayOutputStream();
            ImageIO.write(tile, "PNG", bytes);
            entries.add(new PackEntry(path, bytes.toByteArray()));
            entries.add(new PackEntry(path + ".mcmeta", METADATA));
            strip.append(Component.object(ObjectContents.sprite(Key.key("minecraft", "gui"), Key.key("viewel", id))));
        }
        symbols.put(name, strip.build());
    }
}
