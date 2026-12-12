/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.internal;

import io.github.toxicity188.viewel.definition.CanvasDefinition;
import io.github.toxicity188.viewel.layout.CanvasLayout;
import org.jetbrains.annotations.ApiStatus;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Resolves declarative groups to a bounded, ordered rectangle list at template compilation.
 *
 * @since 1.0.0
 */
@ApiStatus.Internal
public final class CanvasCompiler {
    private CanvasCompiler() {
    }

    /**
     * Resolves the source scene into positioned Canvas elements.
     *
     * @param scene typed scene to arrange
     * @param theme renderer-owned theme ID
     * @return the resolved layout
     * @throws IllegalArgumentException if arrangement or validation fails
     * @since 1.0.0
     */
    public static CanvasLayout compile(CanvasDefinition scene, String theme) {
        int width = scene.width(), height = scene.height(), columns = Objects.requireNonNullElse(scene.columns(), 1);
        var out = new ArrayList<CanvasLayout.Element>();
        arrange(scene.elements(), new CanvasLayout.Rect(0, 0, width, height), "absolute", 1, 0, out, 0, new int[]{512});
        return new CanvasLayout(width, height, columns, theme, out, !Boolean.FALSE.equals(scene.showTitle()));
    }

    private static void arrange(
        List<CanvasDefinition.Node> nodes,
        CanvasLayout.Rect parent,
        String mode,
        int columns,
        int gap,
        List<CanvasLayout.Element> out,
        int depth,
        int[] budget
    ) {
        if (depth > 16 || columns < 1 || columns > 64 || gap < 0 || gap > 512) throw new IllegalArgumentException("Invalid layout group");
        int cursor = 0, rowHeight = 0;
        for (int i = 0; i < nodes.size(); i++) {
            if (--budget[0] < 0) throw new IllegalArgumentException("Layout expansion exceeds limit");
            var node = nodes.get(i);
            int margin = Objects.requireNonNullElse(node.margin(), 0);
            if (margin < 0 || margin > 256) throw new IllegalArgumentException("Invalid inset");
            int cell = (parent.width() - (columns - 1) * gap) / columns;
            int w = Objects.requireNonNullElse(node.width(), (mode.equals("grid") ? cell : parent.width()) - 2 * margin);
            int h = Objects.requireNonNullElse(node.height(), 9);
            int dx = Objects.requireNonNullElse(node.x(), 0), dy = Objects.requireNonNullElse(node.y(), 0);
            if (dx < 0 || dx > 512 || dy < 0 || dy > 512 || w < 1 || w > 512 || h < 1 || h > 512) {
                throw new IllegalArgumentException("Invalid child dimensions");
            }
            switch (mode) {
                case "row" -> {
                    dx += cursor;
                    cursor += w + 2 * margin + gap;
                }
                case "column" -> {
                    dy += cursor;
                    cursor += h + 2 * margin + gap;
                }
                case "grid" -> {
                    if (i > 0 && i % columns == 0) {
                        cursor += rowHeight + gap;
                        rowHeight = 0;
                    }
                    rowHeight = Math.max(rowHeight, dy + h + 2 * margin);
                    dx += (i % columns) * (cell + gap);
                    dy += cursor;
                    if (w + 2 * margin > cell) throw new IllegalArgumentException("Grid cell overflow");
                }
                case "stack", "absolute" -> {
                }
                default -> throw new IllegalArgumentException("Unknown layout: " + mode);
            }
            int available = mode.equals("grid") ? cell : parent.width();
            switch (Objects.requireNonNullElse(node.anchor(), "start")) {
                case "start" -> {
                }
                case "center" -> dx += (available - w - 2 * margin) / 2;
                case "end" -> dx += available - w - 2 * margin;
                default -> throw new IllegalArgumentException("Unknown anchor");
            }
            var rect = new CanvasLayout.Rect(Math.addExact(parent.x(), Math.addExact(dx, margin)), Math.addExact(parent.y(), Math.addExact(dy, margin)), w, h);
            if (rect.x() + w > parent.x() + parent.width() || rect.y() + h > parent.y() + parent.height()) {
                throw new IllegalArgumentException("Canvas group overflow");
            }
            if (node instanceof CanvasDefinition.Group group) {
                int pad = Objects.requireNonNullElse(group.padding(), 0);
                if (pad < 0 || pad > 256) throw new IllegalArgumentException("Invalid padding");
                arrange(group.children(), new CanvasLayout.Rect(rect.x() + pad, rect.y() + pad, w - 2 * pad, h - 2 * pad),
                    Objects.requireNonNull(group.type(), "Missing Canvas layout type"), Objects.requireNonNullElse(group.columns(), 1), Objects.requireNonNullElse(group.gap(), 0), out, depth + 1, budget);
            } else if (node instanceof CanvasDefinition.Widget widget) {
                var placement = new CanvasLayout.Placement(Objects.requireNonNullElse(widget.id(), "cell-" + out.size()), rect,
                    widget.visible(), CanvasLayout.Alignment.valueOf(Objects.requireNonNullElse(widget.align(), "start").toUpperCase(Locale.ROOT)));
                out.add(switch (widget.projection()) {
                    case CanvasDefinition.Action action -> new CanvasLayout.Action(placement,
                        CanvasLayout.ActionKind.valueOf(action.type().toUpperCase(Locale.ROOT).replace('-', '_')),
                        Objects.requireNonNullElse(action.index(), 0), action.sprite(), action.value(), action.enabled());
                    case CanvasDefinition.Text text -> new CanvasLayout.Text(placement, text.value() == null
                        ? new CanvasLayout.BodyText(Objects.requireNonNullElse(text.index(), 0)) : new CanvasLayout.Caption(text.value()));
                    case CanvasDefinition.Item item -> new CanvasLayout.ItemSlot(placement, Objects.requireNonNullElse(item.index(), 0));
                    case CanvasDefinition.Image image -> new CanvasLayout.Image(placement, image.sprite());
                    case CanvasDefinition.Panel panel -> new CanvasLayout.Panel(placement, panel.sprite());
                    case CanvasDefinition.Progress progress -> new CanvasLayout.Progress(placement, progress.value(), progress.sprite());
                    case CanvasDefinition.Spacer ignored -> new CanvasLayout.Spacer(placement);
                });
            }
        }
    }

}
