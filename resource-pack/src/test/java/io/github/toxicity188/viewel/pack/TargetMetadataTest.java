/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.pack;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.zip.ZipInputStream;

import static org.junit.jupiter.api.Assertions.*;

class TargetMetadataTest {
    @Test
    void focusShaderRequiresOptInAndExactFormat() throws Exception {
        var base = new ResourcePack(List.of());
        var target = ResourcePack.Target.MC_26_4;
        var enabled = base.withHiddenFocusBorder(target);
        assertTrue(base.toMap().isEmpty());
        assertEquals(List.of(FocusBorder.path(target)), List.copyOf(enabled.toMap().keySet()));
        for (var release : ResourcePack.Target.values()) {
            var pack = base.withHiddenFocusBorder(release);
            assertTrue(pack.toMap().containsKey(FocusBorder.path(release)));
            assertDoesNotThrow(() -> { pack.zip(release); });
        }
        assertThrows(IllegalArgumentException.class, () -> enabled.zip(ResourcePack.Target.MC_26_3));
        for (var path : List.of(FocusBorder.SHADER, "host/" + FocusBorder.SHADER, FocusBorder.path(target),
            "assets/minecraft/shaders/core/gui.vsh", "host/assets/minecraft/shaders/core/gui.vsh")) {
            assertThrows(IllegalArgumentException.class,
                () -> enabled.merged(java.util.Map.of(path, new byte[0]), ResourcePack.Collision.FAIL));
        }
        assertArrayEquals(enabled.zip(target), enabled.zip(target));
        try (var zip = new ZipInputStream(new ByteArrayInputStream(enabled.zip(target)))) {
            assertEquals("pack.mcmeta", zip.getNextEntry().getName());
            assertTrue(new String(zip.readAllBytes(), StandardCharsets.UTF_8).contains(
                "\"overlays\":{\"entries\":[{\"directory\":\"viewel_focus_104\",\"min_format\":[104,0],\"max_format\":[104,0]}]}"));
            assertEquals(FocusBorder.path(target), zip.getNextEntry().getName());
            assertArrayEquals(enabled.toMap().get(FocusBorder.path(target)), zip.readAllBytes());
            assertNull(zip.getNextEntry());
        }
    }

    @Test
    void exactReleaseFormatsAndLiteralDescription() throws Exception {
        var versions = List.of("1.21.6", "1.21.7", "1.21.8", "1.21.9", "1.21.10", "1.21.11",
            "26.1", "26.1.1", "26.1.2", "26.2", "26.3", "26.4");
        var major = List.of(63, 64, 64, 69, 69, 75, 84, 84, 84, 88, 97, 104);
        var pack = new ResourcePack(List.of());
        assertEquals(versions.size(), ResourcePack.Target.values().length);
        for (int i = 0; i < versions.size(); i++) {
            var target = ResourcePack.Target.find(versions.get(i)).orElseThrow();
            assertEquals(ResourcePack.Target.values()[i], target);
            var bytes = pack.zip(target, "A\"\\\n");
            assertArrayEquals(bytes, pack.zip(target, "A\"\\\n"));
            try (var zip = new ZipInputStream(new ByteArrayInputStream(bytes))) {
                var entry = zip.getNextEntry();
                assertNotNull(entry, "Missing pack metadata entry");
                assertEquals("pack.mcmeta", entry.getName());
                var metadata = new String(zip.readAllBytes(), StandardCharsets.UTF_8);
                String format = "[" + major.get(i) + "," + (i == 10 ? 1 : 0) + "]";
                String fields = i < 3 ? "\"pack_format\":" + major.get(i)
                    : "\"min_format\":" + format + ",\"max_format\":" + format;
                assertEquals("{\"pack\":{\"description\":\"A\\\"\\\\\\u000a\"," + fields + "}}", metadata);
            }
        }
        assertEquals(Optional.empty(), ResourcePack.Target.find("26.4-pre1"));
        assertTrue(pack.toMap().isEmpty());
    }
}
