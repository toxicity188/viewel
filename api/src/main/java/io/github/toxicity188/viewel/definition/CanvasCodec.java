/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.definition;

import io.github.toxicity188.gaml.tree.YamlMapping;
import io.github.toxicity188.gaml.tree.YamlScalar;
import io.github.toxicity188.gaml.tree.YamlSequence;
import io.github.toxicity188.viewel.layout.CanvasLayout;

import java.util.Locale;

final class CanvasCodec {
    private CanvasCodec() {
    }

    static YamlMapping encode(CanvasLayout layout) {
        var scene = new YamlMapping();
        scene.put("width", new YamlScalar(layout.width()));
        scene.put("height", new YamlScalar(layout.height()));
        scene.put("columns", new YamlScalar(layout.columns()));
        scene.put("theme", new YamlScalar(layout.theme()));
        if (!layout.showTitle()) scene.put("show-title", new YamlScalar(false));
        var elements = new YamlSequence();
        for (var element : layout.elements()) {
            var node = new YamlMapping();
            node.put("id", new YamlScalar(element.id()));
            var rect = element.bounds();
            node.put("x", new YamlScalar(rect.x()));
            node.put("y", new YamlScalar(rect.y()));
            node.put("width", new YamlScalar(rect.width()));
            node.put("height", new YamlScalar(rect.height()));
            var type = switch (element) {
                case CanvasLayout.Action action -> {
                    node.put("index", new YamlScalar(action.buttonIndex()));
                    optional(node, "sprite", action.sprite());
                    optional(node, "value", action.selectedKey());
                    optional(node, "enabled", action.enabledKey());
                    yield wire(action.kind());
                }
                case CanvasLayout.Text text -> {
                    switch (text.source()) {
                        case CanvasLayout.Caption caption -> optional(node, "value", caption.key());
                        case CanvasLayout.BodyText body -> node.put("index", new YamlScalar(body.bodyIndex()));
                    }
                    yield "text";
                }
                case CanvasLayout.ItemSlot slot -> {
                    node.put("index", new YamlScalar(slot.bodyIndex()));
                    yield "item-slot";
                }
                case CanvasLayout.Image image -> {
                    optional(node, "sprite", image.sprite());
                    yield "image";
                }
                case CanvasLayout.Panel panel -> {
                    optional(node, "sprite", panel.sprite());
                    yield "panel";
                }
                case CanvasLayout.Progress progress -> {
                    optional(node, "value", progress.progressKey());
                    optional(node, "sprite", progress.sprite());
                    yield "progress";
                }
                case CanvasLayout.Spacer ignored -> "spacer";
            };
            node.put("type", new YamlScalar(type));
            if (element.placement().alignment() != CanvasLayout.Alignment.START) {
                optional(node, "align", wire(element.placement().alignment()));
            }
            optional(node, "visible", element.placement().visibleKey());
            elements.add(node);
        }
        scene.put("elements", elements);
        return scene;
    }

    private static String wire(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    private static void optional(YamlMapping mapping, String key, String value) {
        if (value != null) {
            mapping.put(key, new YamlScalar(value));
        }
    }
}
