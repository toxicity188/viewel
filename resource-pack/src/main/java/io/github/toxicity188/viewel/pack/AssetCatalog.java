/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.pack;

import io.github.toxicity188.gaml.GamlBuilder;
import io.github.toxicity188.gaml.tree.YamlMapping;
import io.github.toxicity188.gaml.tree.YamlNull;
import org.jetbrains.annotations.Unmodifiable;

import javax.imageio.ImageIO;
import java.awt.*;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;

/**
 * Serializable source manifest. Image bytes are read only during pack compilation.
 *
 * @param fields source YAML mapping, copied on input and output
 * @since 1.0.0
 */
public record AssetCatalog(
    YamlMapping fields
) {
    /**
     * Creates a source manifest with its own YAML tree.
     *
     * @param fields source YAML mapping, copied on input and output
     * @since 1.0.0
     */
    public AssetCatalog {
        fields = fields.deepCopy();
    }

    /**
     * Copies the source manifest.
     *
     * @return a detached copy of the manifest mapping
     * @since 1.0.0
     */
    @Override
    public YamlMapping fields() {
        return fields.deepCopy();
    }

    /**
     * Registers the manifest codec with a gaml builder.
     *
     * @param builder builder to configure
     * @return the supplied builder
     * @since 1.0.0
     */
    public static GamlBuilder register(GamlBuilder builder) {
        return builder.registerSerializer(AssetCatalog.class, (v, t, c) -> v == null ? new YamlNull() : v.fields())
            .registerDeserializer(AssetCatalog.class, (v, t, c) -> new AssetCatalog(v.asMapping()));
    }

    /**
     * Supplies a fresh readable stream for each requested asset path.
     *
     * @since 1.0.0
     */
    @FunctionalInterface
    public interface Source {
        /**
         * Opens a fresh stream. The compiler closes the returned stream.
         *
         * @param path validated relative PNG path
         * @return an open stream for the asset
         * @throws IOException if the asset cannot be opened
         * @since 1.0.0
         */
        InputStream open(String path) throws IOException;
    }

    /**
     * Loads and validates sprite images under an existing directory.
     *
     * @param directory asset root
     * @return an immutable map of decoded sprites
     * @throws IOException              if an image cannot be read safely
     * @throws IllegalArgumentException if a sprite declaration is invalid
     * @since 1.0.0
     */
    public @Unmodifiable Map<String, BitmapFont.Sprite> load(Path directory) throws IOException {
        var root = directory.toRealPath();
        return load(relative -> {
            var path = root.resolve(relative).toRealPath();
            if (!path.startsWith(root) || !Files.isRegularFile(path)) throw new IOException("Asset outside root");
            return Files.newInputStream(path);
        });
    }

    /**
     * Loads and validates sprite images from a supplied source.
     *
     * @param source stream factory for validated relative paths
     * @return an immutable map of decoded sprites
     * @throws IOException              if an image cannot be read safely
     * @throws IllegalArgumentException if a sprite declaration is invalid
     * @since 1.0.0
     */
    public @Unmodifiable Map<String, BitmapFont.Sprite> load(Source source) throws IOException {
        if (fields.size() > 256) throw new IllegalArgumentException("Too many sprites");
        var sprites = new TreeMap<String, BitmapFont.Sprite>();
        long pixels = 0, bytes = 0;
        for (var e : fields) {
            var id = e.getKey();
            if (!id.matches("[a-z0-9_]+")) throw new IllegalArgumentException("Invalid sprite id: " + id);
            var def = e.getValue().asMapping();
            if (!Set.of("png", "codepoint", "region", "height", "ascent").containsAll(def.entries().keySet()) || !def.contains("png") || !def.contains("codepoint")) {
                throw new IllegalArgumentException("Invalid sprite: " + id);
            }
            var path = Objects.requireNonNull(def.get("png")).asScalar().asString();
            if (!path.matches("(?:[a-z0-9_-]+/)*[a-z0-9_-]+\\.png")) throw new IllegalArgumentException("Invalid PNG path");
            byte[] data;
            try (var stream = Objects.requireNonNull(source.open(path))) {
                data = stream.readNBytes(1024 * 1024 + 1);
            }
            if (data.length > 1024 * 1024 || (bytes += data.length) > 16 * 1024 * 1024) throw new IOException("PNG byte limit");
            try (var stream = ImageIO.createImageInputStream(new ByteArrayInputStream(data))) {
                var readers = ImageIO.getImageReaders(stream);
                if (!readers.hasNext()) throw new IOException("Invalid PNG: " + path);
                var reader = readers.next();
                try {
                    reader.setInput(stream, true, true);
                    int w = reader.getWidth(0), h = reader.getHeight(0);
                    if (!reader.getFormatName().equalsIgnoreCase("png") || (pixels += (long) w * h) > 1_048_576) {
                        throw new IOException("Unsupported PNG dimensions or format: " + path);
                    }
                    var region = new Rectangle(0, 0, w, h);
                    if (def.contains("region")) {
                        var values = Objects.requireNonNull(def.get("region")).asSequence().elements();
                        if (values.size() != 4) throw new IllegalArgumentException("Expected region [x, y, width, height]: " + id);
                        var coordinates = values.stream().mapToInt(v -> v.asScalar().asInt()).toArray();
                        region = new Rectangle(coordinates[0], coordinates[1], coordinates[2], coordinates[3]);
                    }
                    if (region.isEmpty() || !new Rectangle(0, 0, w, h).contains(region) ||
                        region.width > BitmapFont.MAX_CELL_SIZE || region.height > BitmapFont.MAX_CELL_SIZE) {
                        throw new IllegalArgumentException("Invalid bitmap source region: " + id);
                    }
                    var params = reader.getDefaultReadParam();
                    params.setSourceRegion(region);
                    var heightField = def.get("height");
                    var ascentField = def.get("ascent");
                    int height = heightField == null ? region.height : heightField.asScalar().asInt();
                    int ascent = ascentField == null ? Math.min(7, height) : ascentField.asScalar().asInt();
                    sprites.put(id, new BitmapFont.Sprite(Objects.requireNonNull(def.get("codepoint")).asScalar().asInt(), reader.read(0, params), height, ascent));
                } finally {
                    reader.dispose();
                }
            }
        }
        return Map.copyOf(sprites);
    }
}
