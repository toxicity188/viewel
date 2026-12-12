/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.pack;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Compiles equally sized RGBA cells into one bitmap provider plus signed cursor advances.
 *
 * @since 1.0.0
 */
public final class BitmapFont {
    /**
     * Maximum source cell edge in the Minecraft 26.4 client font texture.
     *
     * @since 1.0.0
     */
    public static final int MAX_CELL_SIZE = 256;

    private BitmapFont() {
    }

    /**
     * A font character and its logical display metrics.
     *
     * @param text    string containing the allocated glyph character
     * @param width   visible ink width in logical pixels
     * @param height  display height in logical pixels
     * @param advance horizontal cursor advance in logical pixels
     * @since 1.0.0
     */
    public record Glyph(
        String text,
        int width,
        int height,
        int advance
    ) {
    }

    /**
     * Compiled pack entries and an immutable lookup of glyph metrics by sprite ID.
     *
     * @param pack   compiled asset-only resource pack
     * @param glyphs glyph metrics indexed by sprite ID
     * @since 1.0.0
     */
    public record Result(
        ResourcePack pack,
        Map<String, Glyph> glyphs
    ) {
        /**
         * Creates a font result with a snapshot of the glyph lookup.
         *
         * @param pack   compiled asset-only resource pack
         * @param glyphs glyph metrics indexed by sprite ID
         * @since 1.0.0
         */
        public Result {
            glyphs = Map.copyOf(glyphs);
        }

        /**
         * Binds all glyphs to their Adventure font.
         *
         * @param font font key in the delivered pack
         * @return an immutable sprite lookup
         * @since 1.0.0
         */
        public Map<String, Component> components(Key font) {
            var result = new HashMap<String, Component>();
            glyphs.forEach((id, glyph) -> result.put(id, Component.text(glyph.text()).font(font)));
            return Map.copyOf(result);
        }
    }

    /**
     * Encodes a signed pixel advance using the font's spacing glyphs.
     *
     * @param pixels signed advance from -1023 through 1023
     * @return the sequence of spacing glyphs
     * @throws IllegalArgumentException if the magnitude exceeds 1023 pixels
     * @since 1.0.0
     */
    public static String space(int pixels) {
        if (Math.abs((long) pixels) > 1023) throw new IllegalArgumentException("Space exceeds 1023 pixels");
        var text = new StringBuilder();
        for (int i = 0; i < 10; i++) {
            if ((Math.abs(pixels) & (1 << i)) != 0) {
                text.append((char) ((pixels < 0 ? 0xe010 : 0xe000) + i));
            }
        }
        return text.toString();
    }

    /**
     * Keys are explicit private-use codepoints. Existing assignments survive asset additions.
     *
     * @param codepoint     allocated Unicode code point
     * @param image         source image retained by reference
     * @param displayHeight height rendered by the bitmap provider
     * @param ascent        bitmap ascent relative to the font baseline
     * @since 1.0.0
     */
    public record Sprite(
        int codepoint,
        BufferedImage image,
        int displayHeight,
        int ascent
    ) {
        /**
         * Creates a sprite with its source height and an ascent of at most seven pixels.
         *
         * @param codepoint allocated Unicode code point
         * @param image     source image retained by reference
         * @throws IllegalArgumentException if bitmap dimensions or display metrics are invalid
         * @since 1.0.0
         */
        public Sprite(int codepoint, BufferedImage image) {
            this(codepoint, image, image.getHeight(), Math.min(7, image.getHeight()));
        }

        /**
         * Creates a sprite using the supplied image and explicit display metrics.
         *
         * @param codepoint     allocated Unicode code point
         * @param image         source image retained by reference
         * @param displayHeight height rendered by the bitmap provider
         * @param ascent        bitmap ascent relative to the font baseline
         * @throws IllegalArgumentException if bitmap dimensions or display metrics are invalid
         * @since 1.0.0
         */
        public Sprite {
            Objects.requireNonNull(image);
            if (displayHeight < 1 || displayHeight > 4096 || ascent > displayHeight) {
                throw new IllegalArgumentException("Invalid bitmap height/ascent for U+" + Integer.toHexString(codepoint));
            }
            if (image.getWidth() > MAX_CELL_SIZE || image.getHeight() > MAX_CELL_SIZE) {
                throw new IllegalArgumentException("Bitmap source cell exceeds 256 pixels: " + image.getWidth() + "x" + image.getHeight());
            }
        }
    }

    private static int inkWidth(BufferedImage image) {
        for (int x = image.getWidth() - 1; x >= 0; x--) {
            for (int y = 0; y < image.getHeight(); y++) {
                if ((image.getRGB(x, y) >>> 24) != 0) return x + 1;
            }
        }
        throw new IllegalArgumentException("Empty bitmap glyph");
    }

    /**
     * Adds independently sized plate glyphs to the same font and resource snapshot.
     *
     * @param namespace pack namespace
     * @param base      compiled pack and font to extend
     * @param plates    additional single-image sprites by glyph ID
     * @return compiled pack and updated glyph map
     * @throws IOException              if a PNG cannot be encoded
     * @throws IllegalArgumentException if a plate declaration is invalid or conflicts with the base font
     * @since 1.0.0
     */
    public static Result plates(String namespace, Result base, Map<String, Sprite> plates) throws IOException {
        var files = new TreeMap<>(base.pack.merged(Map.of(), ResourcePack.Collision.FAIL));
        var glyphs = new TreeMap<>(base.glyphs);
        var path = "assets/" + namespace + "/font/journal.json";
        var original = new String(Objects.requireNonNull(files.get(path)), StandardCharsets.UTF_8);
        var json = new StringBuilder(original.substring(0, original.length() - 2));
        var used = new HashSet<String>();
        glyphs.values().forEach(g -> used.add(g.text));
        var textureFiles = new HashMap<String, String>();
        for (var e : new TreeMap<>(plates).entrySet()) {
            if (!e.getKey().matches("[a-z0-9_]+") || glyphs.containsKey(e.getKey())) throw new IllegalArgumentException("Invalid plate id");
            var s = e.getValue();
            var image = s.image();
            var symbol = Character.toString(s.codepoint());
            if (s.codepoint() < 0xe100 || s.codepoint() > 0xf8ff || !used.add(symbol)) throw new IllegalArgumentException("Invalid plate");
            var out = new ByteArrayOutputStream();
            ImageIO.write(image, "png", out);
            byte[] bytes = out.toByteArray();
            String name = textureFiles.computeIfAbsent(ResourcePack.sha1(bytes), hash -> "font/plate_" + e.getKey() + ".png");
            files.putIfAbsent("assets/" + namespace + "/textures/" + name, bytes);
            json.append(",{\"type\":\"bitmap\",\"file\":\"").append(namespace).append(':').append(name)
                .append("\",\"height\":").append(s.displayHeight()).append(",\"ascent\":").append(s.ascent()).append(",\"chars\":[\"").append(symbol).append("\"]}");
            int width = Math.round(inkWidth(image) * ((float) s.displayHeight() / image.getHeight()));
            glyphs.put(e.getKey(), new Glyph(symbol, width, s.displayHeight(), width + 1));
        }
        files.put(path, json.append("]}").toString().getBytes(StandardCharsets.UTF_8));
        return new Result(new ResourcePack(files.entrySet().stream().map(e -> new PackEntry(e.getKey(), e.getValue())).toList()), glyphs);
    }

    /**
     * Compiles a heterogeneous manifest, grouping the most common cell and display metrics in an atlas.
     *
     * @param namespace pack namespace
     * @param sprites   sprite definitions by glyph ID
     * @return compiled pack and immutable glyph lookup
     * @throws IOException              if a PNG cannot be encoded
     * @throws IllegalArgumentException if the catalog size or sprite declarations are invalid
     * @since 1.0.0
     */
    public static Result compileCatalog(String namespace, Map<String, Sprite> sprites) throws IOException {
        record Metrics(
            int width,
            int height,
            int display,
            int ascent
        ) {
        }
        if (sprites.isEmpty() || sprites.size() > 256) throw new IllegalArgumentException("Invalid font catalog size");
        var groups = new LinkedHashMap<Metrics, Map<String, Sprite>>();
        new TreeMap<>(sprites).forEach((id, s) -> groups.computeIfAbsent(
            new Metrics(s.image().getWidth(), s.image().getHeight(), s.displayHeight(), s.ascent()), key -> new TreeMap<>()).put(id, s));
        var main = groups.entrySet().stream().max(Comparator.comparingInt(e -> e.getValue().size())).orElseThrow();
        var rest = new TreeMap<>(sprites);
        main.getValue().keySet().forEach(rest::remove);
        return plates(namespace, compile(namespace, main.getValue(), main.getKey().display, main.getKey().ascent), rest);
    }

    /**
     * References a fixed cell of a texture already supplied by the host pack or vanilla.
     *
     * @param file       namespaced texture path
     * @param columns    column count
     * @param rows       row count in the texture sheet
     * @param column     zero-based column of the referenced cell
     * @param row        zero-based row of the referenced cell
     * @param codepoint  allocated Unicode code point
     * @param height     display height declared in the bitmap provider
     * @param ascent     bitmap ascent relative to the font baseline
     * @param inkWidth   source width of visible pixels
     * @param cellHeight source cell height in pixels
     * @since 1.0.0
     */
    public record SheetGlyph(
        String file,
        int columns,
        int rows,
        int column,
        int row,
        int codepoint,
        int height,
        int ascent,
        int inkWidth,
        int cellHeight
    ) {
        /**
         * Creates a glyph reference with validated sheet coordinates and display metrics.
         *
         * @param file       namespaced texture path
         * @param columns    column count
         * @param rows       row count in the texture sheet
         * @param column     zero-based column of the referenced cell
         * @param row        zero-based row of the referenced cell
         * @param codepoint  allocated Unicode code point
         * @param height     display height declared in the bitmap provider
         * @param ascent     bitmap ascent relative to the font baseline
         * @param inkWidth   source width of visible pixels
         * @param cellHeight source cell height in pixels
         * @throws IllegalArgumentException if the cell, texture path, code point or display metrics are invalid
         * @since 1.0.0
         */
        public SheetGlyph {
            if (!file.matches("[a-z0-9_.-]+:[a-z0-9_/-]+\\.png") || file.contains("..") ||
                columns < 1 || rows < 1 || (long) columns * rows > 4096 || column < 0 || column >= columns || row < 0 || row >= rows ||
                codepoint < 0xe100 || codepoint > 0xf8ff || height < 1 || height > 4096 || ascent > height ||
                cellHeight < 1 || cellHeight > MAX_CELL_SIZE || inkWidth < 1 || inkWidth > MAX_CELL_SIZE) {
                throw new IllegalArgumentException("Invalid bitmap sheet region: " + file);
            }
        }
    }

    /**
     * Adds glyphs that reference texture cells provided by the host or the client.
     *
     * @param namespace namespace of the base font
     * @param base      compiled font to extend
     * @param cells     referenced cells by glyph ID
     * @return updated pack and glyph map
     * @throws IllegalArgumentException if an ID or codepoint collides
     * @since 1.0.0
     */
    public static Result referenceCells(String namespace, Result base, Map<String, SheetGlyph> cells) {
        var files = new TreeMap<>(base.pack.toMap());
        String path = "assets/" + namespace + "/font/journal.json";
        String source = new String(Objects.requireNonNull(files.get(path)), StandardCharsets.UTF_8);
        var json = new StringBuilder(source.substring(0, source.length() - 2));
        var glyphs = new TreeMap<>(base.glyphs);
        var used = new HashSet<String>();
        glyphs.values().forEach(g -> used.add(g.text));
        for (var entry : new TreeMap<>(cells).entrySet()) {
            var c = entry.getValue();
            String symbol = Character.toString(c.codepoint);
            if (glyphs.containsKey(entry.getKey()) || !used.add(symbol)) throw new IllegalArgumentException("Duplicate sheet glyph: " + entry.getKey());
            var rows = new StringJoiner(",");
            for (int y = 0; y < c.rows; y++) {
                var row = new StringBuilder();
                for (int x = 0; x < c.columns; x++) {
                    row.append(x == c.column && y == c.row ? symbol : "\\u0000");
                }
                rows.add("\"" + row + "\"");
            }
            json.append(",{\"type\":\"bitmap\",\"file\":\"").append(c.file).append("\",\"height\":").append(c.height)
                .append(",\"ascent\":").append(c.ascent).append(",\"chars\":[").append(rows).append("]}");
            int width = Math.round(c.inkWidth * ((float) c.height / c.cellHeight));
            glyphs.put(entry.getKey(), new Glyph(symbol, width, c.height, width + 1));
        }
        files.put(path, json.append("]}").toString().getBytes(StandardCharsets.UTF_8));
        return new Result(new ResourcePack(files.entrySet().stream().map(e -> new PackEntry(e.getKey(), e.getValue())).toList()), glyphs);
    }

    /**
     * Compiles a uniform sprite set using each sprite's source height.
     *
     * @param namespace resource namespace
     * @param sprites   sprites by glyph ID
     * @param ascent    bitmap provider ascent in logical pixels
     * @return compiled pack and glyph map
     * @throws IOException if PNG encoding fails
     * @since 1.0.0
     */
    public static Result compile(String namespace, Map<String, Sprite> sprites, int ascent) throws IOException {
        if (sprites.isEmpty()) throw new IllegalArgumentException("Empty font catalog");
        return compile(namespace, sprites, sprites.values().iterator().next().image().getHeight(), ascent);
    }

    /**
     * Compiles equal source cells at a logical display height independent of the source dimensions.
     *
     * @param namespace     resource namespace
     * @param sprites       sprites by glyph ID
     * @param displayHeight height rendered by the bitmap provider
     * @param ascent        bitmap provider ascent in logical pixels
     * @return compiled pack and glyph map
     * @throws IOException if PNG encoding fails
     * @since 1.0.0
     */
    public static Result compile(String namespace, Map<String, Sprite> sprites, int displayHeight, int ascent) throws IOException {
        return compile(namespace, "journal", "journal", sprites, displayHeight, ascent);
    }

    static Result compile(String namespace, String name, String texture, Map<String, Sprite> sprites, int displayHeight, int ascent) throws IOException {
        if (!namespace.matches("[a-z0-9_]+") || sprites.isEmpty() || sprites.size() > 256) {
            throw new IllegalArgumentException("Invalid font catalog");
        }
        var ordered = new TreeMap<>(sprites);
        var first = ordered.firstEntry().getValue().image();
        int w = first.getWidth(), h = first.getHeight();
        if (displayHeight < 1 || ascent > displayHeight) throw new IllegalArgumentException("Invalid bitmap height or ascent");
        float scale = (float) displayHeight / h;
        if ((double) scale * w + 1.5 > Integer.MAX_VALUE) throw new IllegalArgumentException("Scaled advance exceeds integer range");
        int cols = Math.min(16, sprites.size()), rows = Math.ceilDiv(sprites.size(), cols);
        var atlas = new BufferedImage(w * cols, h * rows, BufferedImage.TYPE_INT_ARGB);
        var graphics = atlas.createGraphics();
        var glyphs = new TreeMap<String, Glyph>();
        var chars = new ArrayList<String>();
        var codes = new HashSet<Integer>();
        var row = new StringBuilder();
        int i = 0;
        try {
            for (var entry : ordered.entrySet()) {
                var sprite = entry.getValue();
                var image = sprite.image();
                int cp = sprite.codepoint();
                if (cp < 0xe100 || cp > 0xf8ff || !codes.add(cp) || image.getWidth() != w || image.getHeight() != h) {
                    throw new IllegalArgumentException("Invalid sprite: " + entry.getKey());
                }
                int width = (int) (inkWidth(image) * scale + 0.5d);
                graphics.drawImage(image, i % cols * w, i / cols * h, null);
                String symbol = Character.toString(cp);
                glyphs.put(entry.getKey(), new Glyph(symbol, width, displayHeight, width + 1));
                row.append(symbol);
                if (++i % cols == 0 || i == sprites.size()) {
                    row.repeat("\\u0000", (cols - i % cols) % cols);
                    chars.add("\"" + row + "\"");
                    row.setLength(0);
                }
            }
        } finally {
            graphics.dispose();
        }
        var advances = new StringJoiner(",");
        for (int bit = 0; bit < 10; bit++) {
            for (int sign : new int[]{1, -1}) {
                advances.add("\"" + space(sign * (1 << bit)) + "\":" + sign * (1 << bit));
            }
        }
        var font = "{\"providers\":[{\"type\":\"space\",\"advances\":{" + advances + "}},{\"type\":\"bitmap\",\"file\":\"" +
            namespace + ":font/" + texture + ".png\",\"height\":" + displayHeight + ",\"ascent\":" + ascent + ",\"chars\":[" + String.join(",", chars) + "]}]}";
        var png = new ByteArrayOutputStream();
        ImageIO.write(atlas, "png", png);
        return new Result(new ResourcePack(List.of(new PackEntry("assets/" + namespace + "/font/" + name + ".json", font.getBytes(StandardCharsets.UTF_8)),
            new PackEntry("assets/" + namespace + "/textures/font/" + texture + ".png", png.toByteArray()))), glyphs);
    }

    /**
     * Starts a compiler for the namespace's journal font.
     *
     * @param namespace lowercase letters, digits and underscores
     * @return a new single-threaded compiler
     * @since 1.0.0
     */
    public static Compiler compiler(String namespace) {
        return new Compiler(namespace);
    }

    /**
     * Compiles up to 256 bitmap sprites. Explicit code points are reserved first.
     * Automatic sprites use free private characters in ascending ID order.
     *
     * @since 1.0.0
     */
    public static final class Compiler {
        private final String namespace;
        private final Map<String, Sprite> sprites = new TreeMap<>();
        private final Map<String, SheetGlyph> cells = new TreeMap<>();

        private Compiler(String namespace) {
            this.namespace = Objects.requireNonNull(namespace);
        }

        /**
         * Snapshots a manifest with explicit code points.
         *
         * @param manifest named bitmap declarations
         * @return this compiler
         * @throws IllegalArgumentException for duplicate IDs or invalid code points
         * @since 1.0.0
         */
        public Compiler sprites(Map<String, Sprite> manifest) {
            manifest.forEach((id, sprite) -> {
                if (sprite.codepoint < 0xe100 || sprite.codepoint > 0xf8ff) {
                    throw new IllegalArgumentException("Invalid code point: " + id);
                }
                snapshot(id, sprite);
            });
            return this;
        }

        /**
         * Reserves an existing texture cell.
         *
         * @param id sprite name
         * @param cell explicit sheet and code point
         * @return this compiler
         * @throws IllegalArgumentException for a duplicate ID
         * @since 1.0.0
         */
        public Compiler reference(String id, SheetGlyph cell) {
            if (sprites.containsKey(id) || cells.putIfAbsent(id, Objects.requireNonNull(cell)) != null) {
                throw new IllegalArgumentException("Duplicate sprite: " + id);
            }
            return this;
        }

        /**
         * Snapshots a sprite with automatic code point allocation.
         *
         * @param id sprite name
         * @param image source pixels
         * @param height logical height
         * @param ascent font ascent
         * @return this compiler
         * @throws IllegalArgumentException for a duplicate ID or invalid bitmap metrics
         * @since 1.0.0
         */
        public Compiler sprite(String id, BufferedImage image, int height, int ascent) {
            snapshot(id, new Sprite(0, image, height, ascent));
            return this;
        }

        private void snapshot(String id, Sprite sprite) {
            var source = sprite.image;
            var image = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_ARGB);
            int width = image.getWidth();
            int height = image.getHeight();
            image.setRGB(0, 0, width, height, source.getRGB(0, 0, width, height, null, 0, width), 0, width);
            add(id, new Sprite(sprite.codepoint, image, sprite.displayHeight, sprite.ascent));
        }

        private void add(String id, Sprite sprite) {
            if (sprites.size() >= 256) throw new IllegalArgumentException("Invalid font catalog size");
            if (cells.containsKey(id) || sprites.putIfAbsent(id, sprite) != null) {
                throw new IllegalArgumentException("Duplicate sprite: " + id);
            }
        }

        /**
         * Tiles a registered skin at native size.
         *
         * @param id new sprite name
         * @param skin registered source ID
         * @param border fixed corner size
         * @param width output width
         * @param height output height
         * @return this compiler
         * @throws IllegalArgumentException for an unknown skin, invalid dimensions or duplicate ID
         * @since 1.0.0
         */
        public Compiler nineSlice(String id, String skin, int border, int width, int height) {
            var source = sprites.get(skin);
            if (source == null) throw new IllegalArgumentException("Unknown skin: " + skin);
            add(id, new Sprite(0, NineSlice.tile(source.image, border, width, height)));
            return this;
        }

        /**
         * Builds an 18-pixel Canvas face for each skin and a shared low-alpha second hit row.
         *
         * @param width button width in logical pixels
         * @param skins registered button skins with five-pixel corners
         * @return this compiler
         * @throws IllegalArgumentException for invalid dimensions, duplicate faces or missing skins
         * @since 1.0.0
         */
        public Compiler button(int width, String... skins) {
            if (width < 10 || width > MAX_CELL_SIZE) throw new IllegalArgumentException("Invalid button width");
            for (var skin : skins) {
                nineSlice(skin + "_face_" + width, skin, 5, width, 18);
            }
            var hit = new BufferedImage(width, 9, BufferedImage.TYPE_INT_ARGB);
            for (int y = 0; y < 9; y++) {
                for (int x = 0; x < width; x++) {
                    hit.setRGB(x, y, 0x01ffffff);
                }
            }
            add("hit_" + width, new Sprite(0, hit));
            return this;
        }

        /**
         * Generates eight-pixel-high Canvas segments of widths 1 through 128 in powers of two.
         *
         * @param skins registered track, fill or button skins
         * @return this compiler
         * @throws IllegalArgumentException for duplicate segments or unknown skins
         * @since 1.0.0
         */
        public Compiler segments(String... skins) {
            for (var skin : skins) {
                for (int width = 1; width <= 128; width *= 2) {
                    nineSlice(skin + "_" + width, skin, width < 4 ? 0 : 1, width, 8);
                }
            }
            return this;
        }

        /**
         * Allocates automatic symbols and encodes the registered assets.
         *
         * @return a detached font snapshot
         * @throws IOException if PNG encoding fails
         * @throws IllegalArgumentException for invalid catalogs, duplicate symbols or exhausted code points
         * @since 1.0.0
         */
        public Result compile() throws IOException {
            var used = new HashSet<Integer>();
            sprites.values().forEach(sprite -> used.add(sprite.codepoint));
            cells.values().forEach(cell -> used.add(cell.codepoint));
            var assigned = new TreeMap<>(sprites);
            int next = 0xe100;
            for (var entry : assigned.entrySet()) {
                var sprite = entry.getValue();
                if (sprite.codepoint != 0) continue;
                while (used.contains(next)) {
                    next++;
                }
                if (next > 0xf8ff) throw new IllegalArgumentException("Bitmap code points exhausted");
                entry.setValue(new Sprite(next++, sprite.image, sprite.displayHeight, sprite.ascent));
            }
            var result = compileCatalog(namespace, assigned);
            return cells.isEmpty() ? result : referenceCells(namespace, result, cells);
        }
    }
}
