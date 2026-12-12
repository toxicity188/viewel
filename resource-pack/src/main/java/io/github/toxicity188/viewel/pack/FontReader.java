/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.pack;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonElement;
import com.google.gson.reflect.TypeToken;
import net.kyori.adventure.key.Key;
import org.jetbrains.annotations.Nullable;

import javax.imageio.ImageIO;
import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.font.FontRenderContext;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.zip.ZipInputStream;

/**
 * Compiles trusted pack font definitions into immutable metrics.
 * Resolve referenced fonts before compiling fonts that depend on them.
 *
 * @since 1.0.0
 */
public final class FontReader {
    private FontReader() {}

    /**
     * Supplies trusted pack assets for font compilation.
     *
     * @since 1.0.0
     */
    @FunctionalInterface
    public interface Assets {
        /**
         * Opens an asset for reading. The compiler closes the returned stream.
         *
         * @param path pack-relative path beginning with {@code assets/}
         * @return an open stream positioned at the start of the asset
         * @throws IOException if the asset cannot be opened
         * @since 1.0.0
         */
        InputStream open(String path) throws IOException;
    }

    private interface Provider {}

    private record Entry(
        Provider provider,
        @Nullable Map<String, Boolean> filter
    ) {}

    private record Definition(List<Entry> providers) {}

    private record Bitmap(
        String file,
        @Nullable Integer height,
        List<String> chars
    ) implements Provider {}

    private record Space(Map<String, Float> advances) implements Provider {}

    private record Reference(String id) implements Provider {}

    private record Bounds(
        String from,
        String to,
        int left,
        int right
    ) {}

    private record Unihex(
        String hex_file,
        @Nullable List<Bounds> size_overrides
    ) implements Provider {}

    private record Ttf(
        String file,
        @Nullable Float size,
        @Nullable Float oversample,
        @Nullable JsonElement skip
    ) implements Provider {}

    // Key.key validates provider types read from JSON at runtime.
    @SuppressWarnings("PatternValidation")
    private static final Gson JSON = new GsonBuilder()
        .registerTypeAdapter(
            Entry.class,
            (JsonDeserializer<Entry>) (json, type, context) -> {
                var definition = json.getAsJsonObject();
                var provider = switch (Key.key(definition.get("type").getAsString()).asString()) {
                    case "minecraft:bitmap" -> Bitmap.class;
                    case "minecraft:space" -> Space.class;
                    case "minecraft:reference" -> Reference.class;
                    case "minecraft:unihex" -> Unihex.class;
                    case "minecraft:ttf" -> Ttf.class;
                    default -> throw new IllegalArgumentException("Unknown font provider: " + json);
                };
                return new Entry(
                    context.deserialize(json, provider),
                    context.deserialize(definition.get("filter"), new TypeToken<Map<String, Boolean>>() {}.getType())
                );
            }
        )
        .create();

    /**
     * Compiles providers with all client font switches disabled.
     * TrueType providers use Java2D approximations.
     *
     * @param base metrics containing the referenced fonts
     * @param font key for the compiled font
     * @param json caller-owned reader for the font definition
     * @param assets source of the provider assets
     * @return a new snapshot containing the compiled font
     * @throws IOException if an asset cannot be read or its format is invalid
     * @throws IllegalArgumentException if a provider type, asset path, or glyph value is invalid
     * @throws NullPointerException if a referenced font has no metrics
     * @since 1.0.0
     */
    public static FontMetrics compile(FontMetrics base, Key font, Reader json, Assets assets) throws IOException {
        return compile(base, font, json, assets, Set.of());
    }

    /**
     * Compiles matching providers in declaration order. TrueType providers use Java2D approximations.
     *
     * @param base metrics containing the referenced fonts
     * @param font key for the compiled font
     * @param json caller-owned reader for the font definition
     * @param assets source of the provider assets
     * @param enabled names of enabled client font switches. All other switches are disabled.
     * @return a new snapshot containing the compiled font
     * @throws IOException if an asset cannot be read or its format is invalid
     * @throws IllegalArgumentException if a provider type, asset path, or glyph value is invalid
     * @throws NullPointerException if a referenced font has no metrics
     * @since 1.0.0
     */
    public static FontMetrics compile(
        FontMetrics base,
        Key font,
        Reader json,
        Assets assets,
        Set<String> enabled
    ) throws IOException {
        var order = new ArrayList<Key>();
        var providers = new ArrayList<FontMetrics>();
        for (var declaration : JSON.fromJson(json, Definition.class).providers) {
            if (declaration.filter != null && declaration.filter.entrySet().stream()
                .anyMatch(e -> enabled.contains(e.getKey()) != e.getValue())) {
                continue;
            }
            var provider = declaration.provider;
            if (provider instanceof Reference(var id)) {
                // Key.key validates the reference read from JSON at runtime.
                @SuppressWarnings("PatternValidation")
                var reference = Key.key(id);
                order.add(reference);
                providers.add(base);
                continue;
            }
            var values = new HashMap<Integer, FontMetrics.Glyph>();
            switch (provider) {
                case Bitmap bitmap -> {
                    try (var stream = assets.open(path(bitmap.file, "textures/"))) {
                        var image = ImageIO.read(stream);
                        if (image == null) throw new IOException("Invalid bitmap: " + bitmap.file);
                        var firstRow = bitmap.chars.getFirst();
                        int columns = firstRow.codePointCount(0, firstRow.length());
                        int w = image.getWidth() / columns;
                        int h = image.getHeight() / bitmap.chars.size();
                        if (w < 1 || h < 1 || w > 256 || h > 256) throw new IOException("Invalid glyph size: " + bitmap.file);
                        float scale = Objects.requireNonNullElse(bitmap.height, 8) / (float) h;
                        for (int row = 0; row < bitmap.chars.size(); row++) {
                            int[] codes = bitmap.chars.get(row).codePoints().toArray();
                            if (codes.length != columns) throw new IOException("Unequal bitmap rows: " + bitmap.file);
                            for (int col = 0; col < columns; col++) {
                                if (codes[col] == 0) continue;
                                int right = 0;
                                for (int y = 0; y < h; y++) {
                                    for (int x = w - 1; x >= right; x--) {
                                        if ((image.getRGB(col * w + x, row * h + y) >>> 24) != 0) {
                                            right = x + 1;
                                            break;
                                        }
                                    }
                                }
                                values.put(codes[col], new FontMetrics.Glyph(Math.round(scale * right) + 1, 1));
                            }
                        }
                    }
                }
                case Space space -> space.advances.forEach((ch, width) ->
                    values.put(code(ch), new FontMetrics.Glyph(width, 1)));
                case Unihex hex -> {
                    try (var zip = new ZipInputStream(assets.open(path(hex.hex_file, "")))) {
                        for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                            if (!entry.getName().endsWith(".hex")) continue;
                            var reader = new BufferedReader(new InputStreamReader(zip, StandardCharsets.US_ASCII));
                            for (String line; (line = reader.readLine()) != null; ) {
                                int colon = line.indexOf(':');
                                int cp = Integer.parseInt(line, 0, colon, 16);
                                String bits = line.substring(colon + 1);
                                int stride = bits.length() / 16;
                                if (!Set.of(2, 4, 6, 8).contains(stride) || bits.length() != 16 * stride) {
                                    throw new IOException("Invalid hex glyph: " + cp);
                                }
                                int mask = 0;
                                for (int i = 0; i < bits.length(); i += stride) {
                                    mask |= Integer.parseUnsignedInt(bits, i, i + stride, 16);
                                }
                                int width = mask == 0
                                    ? stride * 4
                                    : 32 - Integer.numberOfLeadingZeros(mask) - Integer.numberOfTrailingZeros(mask);
                                if (hex.size_overrides != null) {
                                    for (var bounds : hex.size_overrides) {
                                        if (cp >= code(bounds.from) && cp <= code(bounds.to)) {
                                            width = bounds.right - bounds.left + 1;
                                            break;
                                        }
                                    }
                                }
                                int advance = width / 2 + 1;
                                values.put(cp, new FontMetrics.Glyph(advance, 0.5f));
                            }
                        }
                    }
                }
                case Ttf ttf -> {
                    float sample = Objects.requireNonNullElse(ttf.oversample, 1f);
                    if (!(sample > 0)) throw new IllegalArgumentException("Invalid oversample: " + ttf.file);
                    try (var stream = assets.open(path(ttf.file, "font/"))) {
                        var face = Font.createFont(Font.TRUETYPE_FONT, stream)
                            .deriveFont(Objects.requireNonNullElse(ttf.size, 11f) * sample);
                        var render = new FontRenderContext(null, true, true);
                        var skip = new StringBuilder();
                        if (ttf.skip != null) {
                            if (ttf.skip.isJsonArray()) {
                                ttf.skip.getAsJsonArray().forEach(v -> skip.append(v.getAsString()));
                            } else {
                                skip.append(ttf.skip.getAsString());
                            }
                        }
                        for (int cp = 0; cp <= Character.MAX_CODE_POINT; cp++) {
                            if (!face.canDisplay(cp)) continue;
                            String ch = Character.toString(cp);
                            if (skip.indexOf(ch) >= 0) continue;
                            var glyph = face.createGlyphVector(render, ch);
                            values.put(cp, new FontMetrics.Glyph(glyph.getGlyphMetrics(0).getAdvanceX() / sample, 1));
                        }
                    } catch (FontFormatException failure) {
                        throw new IOException("Invalid font: " + ttf.file, failure);
                    }
                }
                default -> throw new IllegalArgumentException("Unknown provider");
            }
            providers.add(base.withFont(font, values));
            order.add(font);
        }
        return base.compose(font, providers, order);
    }

    private static int code(String s) {
        if (s.codePointCount(0, s.length()) != 1) throw new IllegalArgumentException("Expected one code point");
        return s.codePointAt(0);
    }

    private static String path(String location, String prefix) {
        // Key.key validates the asset identifier read from JSON at runtime.
        @SuppressWarnings("PatternValidation")
        var k = Key.key(location);
        if (Arrays.stream(k.value().split("/", -1)).anyMatch(p -> p.isEmpty() || p.equals(".") || p.equals(".."))) {
            throw new IllegalArgumentException("Invalid font asset: " + location);
        }
        return "assets/" + k.namespace() + "/" + prefix + k.value();
    }
}
