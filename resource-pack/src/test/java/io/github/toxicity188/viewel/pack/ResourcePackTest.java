/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.pack;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ResourcePackTest {
    @Test
    void dialogWarningOnlyOverridesTheIdleSpriteOnOptIn() throws Exception {
        var base = ResourcePack.builder().build();
        var path = "assets/minecraft/textures/gui/sprites/dialog/warning_button.png";
        assertSame(base, base.withDialogWarning(ResourcePack.DialogWarning.SHOW));
        var hidden = base.withDialogWarning(ResourcePack.DialogWarning.HIDE);
        assertTrue(base.entries().isEmpty());
        assertEquals(List.of(path), List.copyOf(hidden.toMap().keySet()));
        var image = ImageIO.read(new ByteArrayInputStream(hidden.toMap().get(path)));
        assertEquals(20, image.getWidth());
        assertEquals(20, image.getHeight());
        for (var pixel : image.getRGB(0, 0, 20, 20, null, 0, 20)) {
            assertEquals(0, pixel >>> 24);
        }
        var host = Map.of(path, new byte[]{1});
        assertThrows(IllegalArgumentException.class, () -> hidden.withDialogWarning(ResourcePack.DialogWarning.HIDE));
        assertThrows(IllegalArgumentException.class, () -> hidden.merged(host, ResourcePack.Collision.FAIL));
        assertThrows(IllegalArgumentException.class, () -> hidden.merged(host, ResourcePack.Collision.IDENTICAL));
        assertArrayEquals(host.get(path), hidden.merged(host, ResourcePack.Collision.KEEP).get(path));
        assertArrayEquals(hidden.toMap().get(path), hidden.merged(host, ResourcePack.Collision.REPLACE).get(path));
    }

    @Test
    void twoDisplaySizesShareTextureAndScaleTransparentInk() throws Exception {
        var image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(7, 3, 0xffffffff);
        var base = BitmapFont.compile("rpg", Map.of("small", new BitmapFont.Sprite(0xe101, image)), 7);
        var font = BitmapFont.plates("rpg", base, Map.of("medium", new BitmapFont.Sprite(0xe102, image, 28, 7),
            "large", new BitmapFont.Sprite(0xe103, image, 40, 7)));
        assertEquals(15, font.glyphs().get("medium").advance());
        assertEquals(21, font.glyphs().get("large").advance());
        assertEquals(1, font.pack().entries().stream().filter(e -> e.path().contains("/plate_")).count());
        var face = new BitmapFont.SheetGlyph("minecraft:entity/player/wide/steve.png", 8, 8, 1, 1, 0xe200, 52, 7, 8, 8);
        var referenced = BitmapFont.referenceCells("rpg", font, Map.of("portrait", face));
        assertEquals(53, referenced.glyphs().get("portrait").advance());
        assertEquals(font.pack().entries().size(), referenced.pack().entries().size());
        assertThrows(IllegalArgumentException.class, () -> BitmapFont.referenceCells("rpg", referenced, Map.of("duplicate", face)));
    }

    @Test
    void cropsCellsFromLargeSourceSheet(@TempDir Path directory) throws Exception {
        var sheet = new BufferedImage(512, 256, BufferedImage.TYPE_INT_ARGB);
        sheet.setRGB(511, 255, 0xff12abcd);
        javax.imageio.ImageIO.write(sheet, "png", directory.resolve("sheet.png").toFile());
        var gaml = AssetCatalog.register(new io.github.toxicity188.gaml.GamlBuilder()).create();
        var manifest = "right: {png: sheet.png, codepoint: 57700, region: [256, 0, 256, 256]}";
        var manifestCatalog = gaml.fromYaml(new java.io.StringReader(manifest), AssetCatalog.class);
        assertNotNull(manifestCatalog);
        var region = manifestCatalog.load(directory).get("right").image();
        assertEquals(256, region.getWidth());
        assertEquals(0xff12abcd, region.getRGB(255, 255));
        for (var invalid : List.of("[0, 0, 257, 256]", "[257, 0, 256, 256]")) {
            var catalog = gaml.fromYaml(new java.io.StringReader(manifest.replace("[256, 0, 256, 256]", invalid)), AssetCatalog.class);
            assertNotNull(catalog);
            assertThrows(IllegalArgumentException.class, () -> catalog.load(directory));
        }
    }

    @Test
    void sourceCellLimitsAreIndependentOfDisplayHeightAndAtlasSize() throws Exception {
        for (int edge : List.of(128, 256)) {
            var cell = new BufferedImage(edge, edge, BufferedImage.TYPE_INT_ARGB);
            cell.setRGB(edge - 1, 0, 0xffffffff);
            var sprites = Map.of("left", new BitmapFont.Sprite(0xe110, cell), "right", new BitmapFont.Sprite(0xe111, cell));
            var result = BitmapFont.compile("test", sprites, 512, 512);
            assertEquals(new BitmapFont.Glyph("\ue110", 512, 512, 513), result.glyphs().get("left"));
            var files = result.pack().merged(Map.of(), ResourcePack.Collision.FAIL);
            try (var in = new java.io.ByteArrayInputStream(files.get("assets/test/textures/font/journal.png"))) {
                assertEquals(edge * 2, javax.imageio.ImageIO.read(in).getWidth());
            }
            assertTrue(new String(files.get("assets/test/font/journal.json"), java.nio.charset.StandardCharsets.UTF_8).contains("\"height\":512,\"ascent\":512"));
            assertThrows(IllegalArgumentException.class, () -> BitmapFont.compile("test", sprites, 512, 513));
        }
        for (var dimensions : List.of(new int[]{256, 257}, new int[]{257, 256}, new int[]{512, 512})) {
            var image = new BufferedImage(dimensions[0], dimensions[1], BufferedImage.TYPE_INT_ARGB);
            assertThrows(IllegalArgumentException.class, () -> new BitmapFont.Sprite(0xe110, image));
        }
    }

    @Test
    void immutableMergeAndDeterministicZip(@TempDir Path temp) throws Exception {
        var data = new byte[]{1, 2};
        var entry = new PackEntry("assets/rpg/font/test.json", data);
        var pack = new ResourcePack(List.of(entry));
        data[0] = 3;
        entry.supplier().get()[0] = 4;
        var assets = pack.merged(Map.of(), ResourcePack.Collision.FAIL);
        var exported = new ArrayList<PackEntry>();
        pack.writeTo(exported::add);
        assertEquals(pack.entries(), exported);
        pack.toMap().get(entry.path())[0] = 7;
        assertEquals(1, exported.getFirst().supplier().get()[0]);
        assertArrayEquals(new byte[]{1, 2}, assets.get(entry.path()));
        assertThrows(IllegalArgumentException.class, () -> pack.merged(assets, ResourcePack.Collision.FAIL));
        assertEquals(8, pack.merged(Map.of(entry.path(), new byte[]{8}), ResourcePack.Collision.KEEP).get(entry.path())[0]);
        assertArrayEquals(pack.zip(ResourcePack.Target.MC_26_4), pack.zip(ResourcePack.Target.MC_26_4));
        assertNotEquals(ResourcePack.sha1(pack.zip(ResourcePack.Target.MC_26_3)), ResourcePack.sha1(pack.zip(ResourcePack.Target.MC_26_4)));
        pack.directory(temp.resolve("export"));
        assertArrayEquals(entry.bytes(), Files.readAllBytes(temp.resolve("export").resolve(entry.path())));
    }

    @Test
    void namesAndGlyphMetrics() throws Exception {
        for (var path : List.of("../a", "assets/rpg/font/../x", "pack.mcmeta", "assets/minecraft/shaders/probe", "assets/rpg/font/a\\b")) {
            assertThrows(IllegalArgumentException.class, () -> new PackEntry(path, new byte[0]));
        }
        var image = new BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(4, 2, 0xffffffff);
        var r = BitmapFont.compile("rpg", Map.of("icon", new BitmapFont.Sprite(0xe105, image)), 7);
        assertEquals(new BitmapFont.Glyph("\ue105", 5, 8, 6), r.glyphs().get("icon"));
        assertEquals(3, BitmapFont.space(-7).length());
        assertThrows(IllegalArgumentException.class, () -> BitmapFont.space(Integer.MIN_VALUE));
    }

    @Test
    void nineSlicePreservesEdgesAndTilesInterior() {
        var source = new BufferedImage(4, 4, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 4; y++) {
            for (int x = 0; x < 4; x++) {
                source.setRGB(x, y, 0xff000000 + y * 4 + x);
            }
        }
        var result = NineSlice.tile(source, 1, 9, 7);
        assertEquals(source.getRGB(3, 3), result.getRGB(8, 6));
        assertEquals(source.getRGB(1, 1), result.getRGB(5, 3));
        assertThrows(IllegalArgumentException.class, () -> NineSlice.tile(source, 2, 9, 7));
    }

    @Test
    void compilerReservesExplicitSymbolsAndSnapshotsPixelsInIdOrder() throws Exception {
        var image = new BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(7, 0, -1);
        var fixed = Map.of("fixed", new BitmapFont.Sprite(0xe100, image));
        var first = BitmapFont.compiler("demo").sprite("z", image, 8, 7).sprites(fixed).sprite("a", image, 8, 7);
        var second = BitmapFont.compiler("demo").sprites(fixed).sprite("a", image, 8, 7).sprite("z", image, 8, 7);
        image.setRGB(7, 0, 0);
        var result = first.compile();
        assertEquals(second.compile().glyphs(), result.glyphs());
        assertEquals(9, result.glyphs().get("z").advance());
        var font = Key.key("demo", "journal");
        assertEquals(Component.text("\ue101").font(font), result.components(font).get("a"));
        assertThrows(IllegalArgumentException.class, () -> first.sprite("a", image, 8, 7));
    }

    @Test
    void animatedTilesAndPackMergesOwnTheirData() throws Exception {
        var frame = new BufferedImage(16, 8, BufferedImage.TYPE_INT_ARGB);
        frame.setRGB(8, 0, -1);
        var blank = new BufferedImage(16, 8, BufferedImage.TYPE_INT_ARGB);
        var animation = GuiAnimation.compile(Key.key("demo", "glow"), List.of(blank, frame), 3);
        frame.setRGB(8, 0, 0);
        assertEquals(2, animation.rows().getFirst().children().size());
        var path = "assets/demo/textures/gui/sprites/glow_0_1.png";
        var builder = ResourcePack.builder().merge(animation.pack());
        var pack = builder.build();
        var files = pack.toMap();
        var strip = ImageIO.read(new ByteArrayInputStream(files.get(path)));
        assertEquals(0, strip.getRGB(0, 0));
        assertEquals(-1, strip.getRGB(0, 8));
        assertEquals("{\"animation\":{\"frametime\":3}}", new String(files.get(path + ".mcmeta"), StandardCharsets.UTF_8));
        builder.add(path, new byte[1]);
        assertThrows(IllegalArgumentException.class, builder::build);
        assertEquals(4, pack.entries().size());
        assertThrows(IllegalArgumentException.class, () -> GuiAnimation.compile(Key.key("demo", "bad"), List.of(frame), 0));
    }
}
