/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.paper;

import net.kyori.adventure.text.Component;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertSame;

class FormStyleTest {
    @Test
    void aCatalogWithoutFormDecorationKeepsTheNativeLabel() {
        var catalog = new PaperCanvas.SpriteCatalog() {
            @Override
            public boolean contains(String name) {
                return false;
            }

            @Override
            public Component apply(String name) {
                throw new AssertionError("Unexpected sprite lookup: " + name);
            }
        };
        var label = Component.translatable("gui.done");
        assertSame(label, catalog.formButton(label));
    }
}
