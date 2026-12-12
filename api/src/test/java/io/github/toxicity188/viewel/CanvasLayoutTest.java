/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel;

import io.github.toxicity188.gaml.GamlBuilder;
import io.github.toxicity188.viewel.definition.CanvasDefinition;
import io.github.toxicity188.viewel.definition.ViewDefinition;
import io.github.toxicity188.viewel.definition.ViewelGaml;
import io.github.toxicity188.viewel.internal.CanvasCompiler;
import io.github.toxicity188.viewel.internal.ViewCompiler;
import io.github.toxicity188.viewel.layout.CanvasLayout;
import io.github.toxicity188.viewel.view.ViewBuilder;
import org.junit.jupiter.api.Test;

import java.io.StringReader;

import static org.junit.jupiter.api.Assertions.*;

class CanvasLayoutTest {
    @Test
    void captionsRetainLocalizedComponentsAndCannotLeakIntoNativeBody() {
        var binder = ViewelGaml.registerDefinitions(new GamlBuilder()).create();
        var lexel = io.github.toxicity188.lexel.Lexel.<String>builder().create();
        var source = """
            title: Journal
            renderer: canvas
            canvas:
              width: 128
              height: 72
              captions:
                name: '<gold><bold>[context:nickname]'
              elements:
                - {type: text, value: name, align: end}
            """;
        var context = io.github.toxicity188.lexel.context.Context.builder().put("nickname", "<red>Alias").build();
        var template = new ViewCompiler<String, String>(lexel, java.util.Map.of(), java.util.Map.of(), java.util.Map.of(), java.util.function.UnaryOperator.identity()).compile(binder.fromYaml(source, ViewDefinition.class));
        assertTrue(template.render("player", context).body().isEmpty());
        var caption = template.captions().get("name").build("player", context);
        assertTrue(caption.contains(net.kyori.adventure.text.Component.text("<red>Alias"),
            (component, expected) -> component instanceof net.kyori.adventure.text.TextComponent text && text.content().equals("<red>Alias")));
        var invalid = binder.fromYaml(source.replace("value: name", "value: missing"), ViewDefinition.class);
        assertThrows(IllegalArgumentException.class, () -> new ViewCompiler<String, String>(lexel, java.util.Map.of(), java.util.Map.of(), java.util.Map.of(), java.util.function.UnaryOperator.identity()).compile(invalid));
    }

    @Test
    void gridUsesTallestCellAndResolvesAnchorsInsideEachColumn() throws Exception {
        var source = """
            width: 120
            show-title: false
            height: 72
            elements:
              - type: grid
                columns: 2
                height: 72
                children:
                  - {type: button, index: 0, height: 27}
                  - {type: button, index: 1, height: 9, width: 24, anchor: end}
                  - {type: button, index: 2, height: 18}
            """;
        var gaml = ViewelGaml.registerDefinitions(new GamlBuilder()).create();
        var mapping = gaml.fromYaml(new StringReader(source), CanvasDefinition.class);
        assertNotNull(mapping);
        var elements = CanvasCompiler.compile(mapping, "rpg").elements();
        var binder = ViewelGaml.registerDefinitions(new GamlBuilder()).create();
        var layout = binder.fromYaml(source, CanvasLayout.class);
        assertFalse(layout.showTitle());
        assertEquals(layout, binder.fromYaml(binder.toYaml(layout), CanvasLayout.class));
        var lexel = io.github.toxicity188.lexel.Lexel.<String>builder().create();
        assertEquals(layout, new ViewBuilder<String, String>(lexel.parse("Scene")).canvas(layout).build().canvas().orElseThrow());
        assertEquals(new CanvasLayout.Rect(96, 0, 24, 9), elements.get(1).bounds());
        var third = elements.get(2).bounds();
        assertEquals(27, third.y());
        assertTrue(third.contains(0, 27));
        assertFalse(third.contains(60, 27));
        assertFalse(third.intersects(elements.getFirst().bounds()));
        var overlap = gaml.fromYaml(new StringReader(source.replace("type: grid", "type: stack")), CanvasDefinition.class);
        assertNotNull(overlap);
        assertThrows(IllegalArgumentException.class, () -> CanvasCompiler.compile(overlap, "rpg"));
    }
}
