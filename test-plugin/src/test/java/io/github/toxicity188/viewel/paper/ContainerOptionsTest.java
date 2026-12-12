/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.paper;

import io.github.toxicity188.gaml.GamlBuilder;
import io.github.toxicity188.viewel.view.ViewContent;
import net.kyori.adventure.text.Component;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.StringReader;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ContainerOptionsTest {
    @Test
    void bindsEveryChestSizeAndOptionalReferences() throws IOException {
        var gaml = new GamlBuilder().create();
        for (int rows = 1; rows <= 6; rows++) {
            int last = rows * 9 - 1;
            var source = "rows: " + rows + "\nslots: [{slot: " + last + ", body: 0}]";
            var options = gaml.fromYaml(new StringReader(source), PaperContainer.Options.class);
            assertNotNull(options);
            assertEquals(rows, options.rows());
            assertEquals(List.of(new PaperContainer.Slot(last, 0, null, null)), options.slots());
            assertNull(options.background());
        }
    }

    @Test
    void validatesReferencesAgainstEachRenderedFrame() {
        var bodies = List.of(new ViewContent.Text<String>(Component.text("info")), new ViewContent.Item<>("item"));
        var valid = new PaperContainer.Slot(0, 1, 0, 0);
        new PaperContainer.Options(1, List.of(valid), null).validate(bodies, 1);
        for (var invalid : List.of(
            new PaperContainer.Slot(8, 2, null, null),
            new PaperContainer.Slot(8, 0, 1, null),
            new PaperContainer.Slot(8, 0, null, 2),
            new PaperContainer.Slot(8, 0, null, 1)
        )) {
            var options = new PaperContainer.Options(1, List.of(valid, invalid), null);
            var failure = assertThrows(IllegalArgumentException.class, () -> options.validate(bodies, 1));
            assertTrue(failure.getMessage().contains("slot 8"));
        }
    }

    @Test
    void rejectsInvalidSizesCollisionsAndReferences() {
        var first = new PaperContainer.Slot(0, 0, null, null);
        for (int rows : List.of(0, 7)) {
            assertThrows(IllegalArgumentException.class, () -> new PaperContainer.Options(rows, List.of(first), null));
        }
        assertThrows(IllegalArgumentException.class, () -> new PaperContainer.Options(1, List.of(first, first), null));
        for (var invalid : List.of(
            new PaperContainer.Slot(9, 0, null, null),
            new PaperContainer.Slot(-1, 0, null, null),
            new PaperContainer.Slot(0, -1, null, null),
            new PaperContainer.Slot(0, 0, -1, null),
            new PaperContainer.Slot(0, 0, null, -1)
        )) {
            assertThrows(IllegalArgumentException.class, () -> new PaperContainer.Options(1, List.of(invalid), null));
        }
    }
}
