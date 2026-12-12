/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.pack;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.Style;
import net.kyori.adventure.text.format.TextDecoration;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Unmodifiable;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable font metrics for measuring and laying out literal text in logical pixels.
 * Each font lookup uses the ordered providers in this snapshot. Italic styling does not affect advance.
 *
 * @since 1.0.0
 */
public final class FontMetrics {
    private static final Key DEFAULT = Key.key("minecraft", "default");
    private static final Glyph MISSING = new Glyph(6, 1);
    private static final FontMetrics VANILLA = vanilla();

    private final Map<Key, List<Table>> fonts;

    /**
     * Cursor advances for one glyph. Both values may be negative.
     *
     * @param advance horizontal cursor advance in logical pixels
     * @param boldOffset additional advance when bold, in logical pixels
     * @since 1.0.0
     */
    public record Glyph(
        float advance,
        float boldOffset
    ) {
        /**
         * Creates a glyph from finite advances.
         *
         * @param advance horizontal cursor advance in logical pixels
         * @param boldOffset additional advance when bold, in logical pixels
         * @throws IllegalArgumentException if either value is not finite
         * @since 1.0.0
         */
        public Glyph {
            if (!Float.isFinite(advance) || !Float.isFinite(boldOffset)) {
                throw new IllegalArgumentException("Invalid advance");
            }
        }
    }

    private record Table(
        int[] starts,
        int[] ends,
        Glyph[] glyphs
    ) {
        @Nullable Glyph find(int cp) {
            int i = Arrays.binarySearch(starts, cp);
            if (i < 0) i = -i - 2;
            return i >= 0 && cp <= ends[i] ? glyphs[i] : null;
        }
    }

    private FontMetrics(Map<Key, List<Table>> fonts) {
        this.fonts = Map.copyOf(fonts);
    }

    /**
     * Metrics generated from 26.4 default fonts with uniform and Japanese variants disabled.
     *
     * @return the shared immutable metrics
     * @since 1.0.0
     */
    @Contract(pure = true)
    public static FontMetrics vanilla26_4() {
        return VANILLA;
    }

    private static FontMetrics vanilla() {
        try (var input = Objects.requireNonNull(FontMetrics.class.getResourceAsStream("default-26.4.bin"))) {
            return new FontMetrics(Map.of()).withRanges(DEFAULT, input, null);
        } catch (IOException failure) {
            throw new ExceptionInInitializerError(failure);
        }
    }

    /**
     * Replaces a font with metrics from sorted, nonoverlapping, inclusive code point ranges.
     *
     * @param key font to replace
     * @param input stream of big-endian records containing two 32-bit code points followed by
     *              two 32-bit floats for advance and bold offset. The caller closes the stream.
     * @param reference existing fallback font, or {@code null} for no fallback
     * @return a new metrics snapshot
     * @throws IOException if reading fails or the range boundaries or record length are invalid
     * @throws IllegalArgumentException if an advance or bold offset is not finite
     * @throws NullPointerException if the specified fallback font has no metrics
     * @since 1.0.0
     */
    public FontMetrics withRanges(Key key, InputStream input, @Nullable Key reference) throws IOException {
        var bytes = ByteBuffer.wrap(input.readNBytes(16 * 0x110000 + 1));
        if (bytes.remaining() % 16 != 0) throw new IOException("Invalid metrics length");
        int n = bytes.remaining() / 16;
        var table = new Table(new int[n], new int[n], new Glyph[n]);
        for (int i = 0; i < n; i++) {
            table.starts[i] = bytes.getInt();
            table.ends[i] = bytes.getInt();
            table.glyphs[i] = new Glyph(bytes.getFloat(), bytes.getFloat());
            if (table.starts[i] < 0
                || table.ends[i] > Character.MAX_CODE_POINT
                || table.ends[i] < table.starts[i]
                || i > 0 && table.starts[i] <= table.ends[i - 1]) {
                throw new IOException("Invalid metrics range");
            }
        }
        var layers = new ArrayList<Table>();
        layers.add(table);
        if (reference != null) layers.addAll(Objects.requireNonNull(fonts.get(reference)));
        var next = new HashMap<>(fonts);
        next.put(key, List.copyOf(layers));
        return new FontMetrics(next);
    }

    /**
     * Replaces a font with an independent snapshot of its resolved provider metrics.
     *
     * @param key font to replace
     * @param metrics glyphs keyed by Unicode code point
     * @return a new metrics snapshot
     * @throws IllegalArgumentException if a code point is outside the Unicode range
     * @throws NullPointerException if the map contains a null key or glyph
     * @since 1.0.0
     */
    @Contract("_, _ -> new")
    public FontMetrics withFont(Key key, Map<Integer, Glyph> metrics) {
        return withFont(key, metrics, null);
    }

    /**
     * Replaces a font with a glyph snapshot and an optional lower-priority fallback.
     *
     * @param key font to replace
     * @param metrics glyphs keyed by Unicode code point
     * @param reference existing fallback font, or {@code null} for no fallback
     * @return a new metrics snapshot
     * @throws IllegalArgumentException if a code point is outside the Unicode range
     * @throws NullPointerException if the map contains a null key or glyph, or the specified
     *                              fallback font has no metrics
     * @since 1.0.0
     */
    @Contract("_, _, _ -> new")
    public FontMetrics withFont(Key key, Map<Integer, Glyph> metrics, @Nullable Key reference) {
        var starts = metrics.keySet().stream().mapToInt(Integer::intValue).sorted().toArray();
        var glyphs = new Glyph[starts.length];
        for (int i = 0; i < starts.length; i++) {
            if (!Character.isValidCodePoint(starts[i])) throw new IllegalArgumentException("Invalid code point");
            glyphs[i] = Objects.requireNonNull(metrics.get(starts[i]));
        }
        var next = new HashMap<>(fonts);
        var providers = new ArrayList<Table>();
        providers.add(new Table(starts, starts, glyphs));
        if (reference != null) providers.addAll(Objects.requireNonNull(fonts.get(reference), "Unknown font: " + reference));
        next.put(key, List.copyOf(providers));
        return new FontMetrics(next);
    }

    /**
     * Replaces a font with advances for generated single-code-point sprites and signed spaces.
     *
     * @param key font to replace
     * @param catalog generated bitmap font and its measured glyphs
     * @return a new metrics snapshot
     * @since 1.0.0
     */
    @Contract("_, _ -> new")
    public FontMetrics withBitmap(Key key, BitmapFont.Result catalog) {
        var glyphs = new HashMap<Integer, Glyph>();
        for (int bit = 0; bit < 10; bit++) {
            int step = 1 << bit;
            for (int offset : new int[]{step, -step}) {
                glyphs.put(BitmapFont.space(offset).codePointAt(0), new Glyph(offset, 1));
            }
        }
        catalog.glyphs().values().forEach(g -> {
            if (g.text().codePointCount(0, g.text().length()) == 1) {
                glyphs.put(g.text().codePointAt(0), new Glyph(g.advance(), 1));
            }
        });
        return withFont(key, glyphs);
    }

    FontMetrics compose(Key key, List<FontMetrics> providers, List<Key> keys) {
        var tables = new ArrayList<Table>();
        for (int i = 0; i < keys.size(); i++) {
            tables.addAll(Objects.requireNonNull(providers.get(i).fonts.get(keys.get(i)), "Unknown font: " + keys.get(i)));
        }
        var next = new HashMap<>(fonts);
        next.put(key, List.copyOf(tables));
        return new FontMetrics(next);
    }

    /**
     * Looks up a glyph, using the missing glyph for unknown fonts or characters.
     *
     * @param key font to search
     * @param cp Unicode code point to look up
     * @return the resolved glyph or the missing glyph with advance 6 and bold offset 1
     * @since 1.0.0
     */
    @Contract(pure = true)
    public Glyph glyph(Key key, int cp) {
        for (var table : fonts.getOrDefault(key, List.of())) {
            var glyph = table.find(cp);
            if (glyph != null) return glyph;
        }
        return MISSING;
    }

    /**
     * Measures literal component runs and their children. Resolve translations and objects before calling.
     *
     * @param component text tree with optional inherited font and bold styles
     * @return total signed advance in logical pixels
     * @since 1.0.0
     */
    @Contract(pure = true)
    public float advance(Component component) {
        return advance(component, DEFAULT, false);
    }

    /**
     * Fits the first line into a fixed slot, retaining inherited styles and whole code points.
     *
     * @param text literal text tree to fit
     * @param limit available width in logical pixels
     * @return the original component if it fits on one line, or the fitted first line with an
     *         ellipsis when space permits
     * @since 1.0.0
     */
    public Component ellipsize(Component text, int limit) {
        var runs = new ArrayList<TextComponent>();
        flatten(text, Style.empty(), runs);
        if (runs.stream().noneMatch(r -> r.content().contains("\n")) && advance(text) <= limit) return text;
        var out = Component.text();
        float used = 0;
        for (var run : runs) {
            String value = run.content();
            var marker = Component.text("…").style(run.style());
            float suffix = advance(marker);
            int i = 0;
            while (i < value.length()) {
                int cp = value.codePointAt(i);
                var glyph = glyph(Objects.requireNonNullElse(run.font(), DEFAULT), cp);
                boolean bold = run.decoration(TextDecoration.BOLD) == TextDecoration.State.TRUE;
                float next = used + glyph.advance + (bold ? glyph.boldOffset : 0);
                if (cp == '\n' || next + suffix > limit) {
                    out.append(run.content(value.substring(0, i)));
                    if (used + suffix <= limit) out.append(marker);
                    return out.build();
                }
                used = next;
                i += Character.charCount(cp);
            }
            out.append(run);
        }
        return out.build();
    }

    private static void flatten(Component text, Style parent, List<TextComponent> runs) {
        var style = text.style().merge(parent, Style.Merge.Strategy.IF_ABSENT_ON_TARGET);
        if (text instanceof TextComponent literal && !literal.content().isEmpty()) {
            runs.add(Component.text(literal.content()).style(style));
        }
        for (var child : text.children()) {
            flatten(child, style, runs);
        }
    }

    /**
     * Wraps literal text on code-point boundaries, respecting explicit newlines and the row budget.
     *
     * @param text literal text tree to wrap
     * @param width positive row width in logical pixels
     * @param rows positive maximum row count
     * @return unmodifiable list of rows in display order. The last row uses an ellipsis when
     *         text is truncated and space permits.
     * @throws IllegalArgumentException if either dimension is less than one
     * @since 1.0.0
     */
    public @Unmodifiable List<Component> lines(Component text, int width, int rows) {
        if (width < 1 || rows < 1) throw new IllegalArgumentException("Expected positive text dimensions");
        var runs = new ArrayList<TextComponent>();
        flatten(text, Style.empty(), runs);
        if (advance(text) <= width && runs.stream().noneMatch(r -> r.content().contains("\n"))) return List.of(text);
        var result = new ArrayList<Component>();
        var line = Component.text();
        float used = 0;
        for (var run : runs) {
            String value = run.content();
            for (int i = 0; i < value.length(); ) {
                int cp = value.codePointAt(i);
                i += Character.charCount(cp);
                var piece = run.content(Character.toString(cp));
                float step = advance(piece);
                if (cp == '\n' || used + step > width) {
                    if (result.size() == rows - 1) {
                        result.add(ellipsize(line.append(piece).append(Component.newline()).build(), width));
                        return List.copyOf(result);
                    }
                    result.add(line.build());
                    line = Component.text();
                    used = 0;
                    if (cp == '\n') continue;
                }
                if (step <= width) {
                    line.append(piece);
                    used += step;
                }
            }
        }
        result.add(line.build());
        return List.copyOf(result);
    }

    private float advance(Component component, Key inherited, boolean parentBold) {
        var font = Objects.requireNonNullElse(component.font(), inherited);
        boolean bold = switch (component.decoration(TextDecoration.BOLD)) {
            case TRUE -> true;
            case FALSE -> false;
            case NOT_SET -> parentBold;
        };
        float width = 0;
        if (component instanceof TextComponent text) {
            var s = text.content();
            for (int i = 0; i < s.length(); ) {
                int cp = s.codePointAt(i);
                var metric = glyph(font, cp);
                width += metric.advance + (bold ? metric.boldOffset : 0);
                i += Character.charCount(cp);
            }
        }
        for (var child : component.children()) {
            width += advance(child, font, bold);
        }
        return width;
    }
}
