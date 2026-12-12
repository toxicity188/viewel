/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.definition;

import io.github.toxicity188.gaml.annotation.YamlNullable;
import io.github.toxicity188.gaml.annotation.SerializedName;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Source dimensions and nodes of a Canvas scene. Layout is resolved during compilation.
 *
 * @param width    logical width in pixels
 * @param height   logical height in pixels
 * @param columns  action column count, or null for one
 * @param elements ordered scene nodes
 * @param captions caption provider references keyed by ID, or null for none
 * @param showTitle whether to show the native header text, or null for true
 * @since 1.0.0
 */
public record CanvasDefinition(
    Integer width,
    Integer height,
    @YamlNullable @Nullable Integer columns,
    @YamlNullable List<Node> elements,
    @YamlNullable Map<String, ViewDefinition.Provider> captions,
    @SerializedName("show-title") @YamlNullable @Nullable Boolean showTitle
) {
    /**
     * Creates a source scene with the native title visible.
     *
     * @param width width in logical pixels
     * @param height height in logical pixels
     * @param columns action column count, or null for one
     * @param elements ordered source nodes, or null for an empty scene
     * @param captions caption providers keyed by ID, or null for none
     * @since 1.0.0
     */
    public CanvasDefinition(
        Integer width,
        Integer height,
        Integer columns,
        List<Node> elements,
        Map<String, ViewDefinition.Provider> captions
    ) {
        this(width, height, columns, elements, captions, null);
    }

    /**
     * Snapshots the elements and captions for a source scene.
     *
     * @param width    width in logical pixels
     * @param height   height in logical pixels
     * @param columns  action column count, or null for one
     * @param captions caption provider references keyed by ID, or null for none
     * @param elements ordered source nodes, or null for an empty scene
     * @param showTitle whether to show the native header text, or null for true
     * @since 1.0.0
     */
    public CanvasDefinition {
        Objects.requireNonNull(width, "Missing Canvas width");
        Objects.requireNonNull(height, "Missing Canvas height");
        elements = ViewDefinition.list(elements);
        captions = ViewDefinition.map(captions);
    }

    /**
     * Common placement fields shared by widgets and containers.
     *
     * @since 1.0.0
     */
    public sealed interface Node permits Widget, Group {
        /**
         * Reads the optional horizontal offset.
         *
         * @return the horizontal offset, or null for zero
         * @since 1.0.0
         */
        @YamlNullable
        @Nullable Integer x();

        /**
         * Reads the optional vertical offset.
         *
         * @return the vertical offset, or null for zero
         * @since 1.0.0
         */
        @YamlNullable
        @Nullable Integer y();

        /**
         * Reads the optional width override.
         *
         * @return the width in pixels, or null to let the container choose
         * @since 1.0.0
         */
        @YamlNullable
        @Nullable Integer width();

        /**
         * Reads the optional height override.
         *
         * @return the height in pixels, or null for the default line height
         * @since 1.0.0
         */
        @YamlNullable
        @Nullable Integer height();

        /**
         * Reads the optional outer inset.
         *
         * @return the margin in pixels, or null for zero
         * @since 1.0.0
         */
        @YamlNullable
        @Nullable Integer margin();

        /**
         * Reads the optional horizontal anchor.
         *
         * @return the horizontal anchor, or null for start
         * @since 1.0.0
         */
        @YamlNullable
        @Nullable String anchor();
    }

    /**
     * A positioned element and its typed source of ink or interaction.
     *
     * @param id         optional scene-local element ID
     * @param x          horizontal offset, or null for zero
     * @param y          vertical offset, or null for zero
     * @param width      width override in pixels, or null to use the available width
     * @param height     height override in pixels, or null for a nine-pixel line
     * @param margin     outer inset in pixels, or null for zero
     * @param anchor     horizontal anchor, or null for start
     * @param visible    boolean context key determining visibility, or null for always visible
     * @param align      text alignment within the allocation, or null for start
     * @param projection typed projection resolved within the layout
     * @since 1.0.0
     */
    public record Widget(
        @YamlNullable @Nullable String id,
        @YamlNullable @Nullable Integer x,
        @YamlNullable @Nullable Integer y,
        @YamlNullable @Nullable Integer width,
        @YamlNullable @Nullable Integer height,
        @YamlNullable @Nullable Integer margin,
        @YamlNullable @Nullable String anchor,
        @YamlNullable @Nullable String visible,
        @YamlNullable @Nullable String align,
        Projection projection
    ) implements Node {
        /**
         * Creates a positioned widget with a required typed projection.
         *
         * @param id         optional scene-local element ID
         * @param x          horizontal offset, or null for zero
         * @param y          vertical offset, or null for zero
         * @param width      width override in pixels, or null to use the available width
         * @param height     height override in pixels, or null for a nine-pixel line
         * @param margin     outer inset in pixels, or null for zero
         * @param anchor     horizontal anchor, or null for start
         * @param visible    boolean context key determining visibility, or null for always visible
         * @param align      text alignment within the allocation, or null for start
         * @param projection typed projection resolved within the layout
         * @since 1.0.0
         */
        public Widget {
            Objects.requireNonNull(projection);
        }
    }

    /**
     * The supported sources for an explicitly positioned element.
     *
     * @since 1.0.0
     */
    public sealed interface Projection permits Action, Text, Item, Image, Panel, Progress, Spacer {
    }

    /**
     * Button projection and optional state-driven appearance.
     *
     * @param type    button, icon-button, checkbox or tab
     * @param index   zero-based projection index, or null for zero
     * @param sprite  optional action skin or icon identifier
     * @param value   selected-state context key, or null for unselected
     * @param enabled boolean context key for whether the action is enabled, or null for enabled
     * @since 1.0.0
     */
    public record Action(
        String type,
        @YamlNullable @Nullable Integer index,
        @YamlNullable @Nullable String sprite,
        @YamlNullable @Nullable String value,
        @YamlNullable @Nullable String enabled
    ) implements Projection {
    }

    /**
     * Caption name or rendered body index.
     *
     * @param index zero-based projection index, or null for zero
     * @param value caption key, or null to project a body entry
     * @since 1.0.0
     */
    public record Text(
        @YamlNullable @Nullable Integer index,
        @YamlNullable @Nullable String value
    ) implements Projection {
    }

    /**
     * Rendered body index for an item icon.
     *
     * @param index zero-based projection index, or null for zero
     * @since 1.0.0
     */
    public record Item(
        @YamlNullable @Nullable Integer index
    ) implements Projection {
    }

    /**
     * Pack sprite.
     *
     * @param sprite pack sprite identifier
     * @since 1.0.0
     */
    public record Image(
        String sprite
    ) implements Projection {
    }

    /**
     * Panel with an optional pack sprite override.
     *
     * @param sprite sprite override, or null for the default panel
     * @since 1.0.0
     */
    public record Panel(
        @YamlNullable @Nullable String sprite
    ) implements Projection {
    }

    /**
     * Value key and optional fill sprite.
     *
     * @param value  numeric progress context key
     * @param sprite fill sprite override, or null for the default fill
     * @since 1.0.0
     */
    public record Progress(
        String value,
        @YamlNullable @Nullable String sprite
    ) implements Projection {
    }

    /**
     * Area without ink.
     *
     * @since 1.0.0
     */
    public record Spacer() implements Projection {
    }

    /**
     * A positioned container that arranges its children in encounter order.
     *
     * @param type     child placement mode
     * @param x        horizontal offset, or null for zero
     * @param y        vertical offset, or null for zero
     * @param width    width override in pixels, or null to use the available width
     * @param height   height override in pixels, or null for a nine-pixel line
     * @param margin   outer inset in pixels, or null for zero
     * @param anchor   horizontal anchor, or null for start
     * @param padding  inner inset in pixels, or null for zero
     * @param gap      space between children in pixels, or null for zero
     * @param columns  grid column count, or null for one
     * @param children ordered children copied into an immutable list
     * @since 1.0.0
     */
    public record Group(
        String type,
        @YamlNullable @Nullable Integer x,
        @YamlNullable @Nullable Integer y,
        @YamlNullable @Nullable Integer width,
        @YamlNullable @Nullable Integer height,
        @YamlNullable @Nullable Integer margin,
        @YamlNullable @Nullable String anchor,
        @YamlNullable @Nullable Integer padding,
        @YamlNullable @Nullable Integer gap,
        @YamlNullable @Nullable Integer columns,
        List<Node> children
    ) implements Node {
        /**
         * Creates a layout container with a snapshot of its children.
         *
         * @param type     child placement mode
         * @param x        horizontal offset, or null for zero
         * @param y        vertical offset, or null for zero
         * @param width    width override in pixels, or null to use the available width
         * @param height   height override in pixels, or null for a nine-pixel line
         * @param margin   outer inset in pixels, or null for zero
         * @param anchor   horizontal anchor, or null for start
         * @param padding  inner inset in pixels, or null for zero
         * @param gap      space between children in pixels, or null for zero
         * @param columns  grid column count, or null for one
         * @param children ordered children copied into an immutable list
         * @since 1.0.0
         */
        public Group {
            children = List.copyOf(children);
        }
    }
}
