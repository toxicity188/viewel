/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.layout;

import io.github.toxicity188.lexel.context.Context;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;

/**
 * Resolved scene in logical GUI pixels. Element origins must align to the nine-pixel text baseline.
 *
 * @param width    scene width
 * @param height   scene height
 * @param columns  action columns for a scene without explicit elements
 * @param theme    renderer-owned theme identifier
 * @param elements ordered immutable scene elements
 * @param showTitle whether to show the native header text
 * @since 1.0.0
 */
public record CanvasLayout(
    int width,
    int height,
    int columns,
    String theme,
    List<Element> elements,
    boolean showTitle
) {
    /**
     * Creates a resolved scene with the native title visible.
     *
     * @param width scene width in logical GUI pixels
     * @param height scene height in logical GUI pixels
     * @param columns action column count for a scene without explicit elements
     * @param theme renderer-owned theme identifier
     * @param elements ordered scene elements, snapshotted on construction
     * @throws IllegalArgumentException if the layout violates Canvas bounds or projection constraints
     * @since 1.0.0
     */
    public CanvasLayout(int width, int height, int columns, String theme, List<Element> elements) {
        this(width, height, columns, theme, elements, true);
    }

    /**
     * Half-open rectangle shared by paint and interaction.
     *
     * @param x      horizontal offset in logical pixels
     * @param y      vertical offset in logical pixels
     * @param width  width in logical pixels
     * @param height height in logical pixels
     * @since 1.0.0
     */
    public record Rect(
        int x,
        int y,
        int width,
        int height
    ) {
        /**
         * Creates a bounded half-open rectangle in logical pixels.
         *
         * @param x      horizontal offset in logical pixels
         * @param y      vertical offset in logical pixels
         * @param width  width in logical pixels
         * @param height height in logical pixels
         * @throws IllegalArgumentException if coordinates or dimensions are outside the Canvas bounds
         * @since 1.0.0
         */
        public Rect {
            if (x < 0 || y < 0 || width < 1 || height < 1 || x > 512 || y > 512 || width > 512 || height > 512) {
                throw new IllegalArgumentException("Invalid canvas bounds");
            }
        }

        /**
         * Tests whether a pixel falls inside this half-open rectangle.
         *
         * @param px horizontal pixel coordinate
         * @param py vertical pixel coordinate
         * @return whether the point is inside the rectangle
         * @since 1.0.0
         */
        public boolean contains(int px, int py) {
            return px >= x && px < x + width && py >= y && py < y + height;
        }

        /**
         * Tests whether two half-open rectangles share a nonempty area.
         *
         * @param other rectangle to compare
         * @return whether the rectangles overlap
         * @since 1.0.0
         */
        public boolean intersects(Rect other) {
            return x < other.x + other.width && other.x < x + width && y < other.y + other.height && other.y < y + height;
        }
    }

    /**
     * Placement and optional boolean visibility key shared by scene elements.
     *
     * @param id         declaration identifier
     * @param bounds     resolved bounds in logical GUI pixels
     * @param visibleKey boolean context key controlling visibility, or null for always visible
     * @param alignment  horizontal alignment in the allocation
     * @since 1.0.0
     */
    public record Placement(
        String id,
        Rect bounds,
        @Nullable String visibleKey,
        Alignment alignment
    ) {
        /**
         * Creates a resolved placement for a Canvas element.
         *
         * @param id         declaration identifier
         * @param bounds     resolved bounds in logical GUI pixels
         * @param visibleKey boolean context key controlling visibility, or null for always visible
         * @param alignment  horizontal alignment in the allocation
         * @since 1.0.0
         */
        public Placement {
            if (id.isBlank()) throw new IllegalArgumentException("Empty Canvas element ID");
            Objects.requireNonNull(bounds);
            Objects.requireNonNull(alignment);
        }
    }

    /**
     * Horizontal placement of ink within element bounds.
     *
     * @since 1.0.0
     */
    public enum Alignment {
        /**
         * Aligns ink to the left edge of the allocation.
         *
         * @since 1.0.0
         */
        START,
        /**
         * Centers ink horizontally within the allocation.
         *
         * @since 1.0.0
         */
        CENTER,
        /**
         * Aligns ink to the right edge of the allocation.
         *
         * @since 1.0.0
         */
        END
    }

    /**
     * One operation in the Canvas scene.
     *
     * @since 1.0.0
     */
    public sealed interface Element permits Action, Text, ItemSlot, Image, Panel, Progress, Spacer {
        /**
         * Describes the element's position, alignment and visibility key.
         *
         * @return the resolved placement
         * @since 1.0.0
         */
        Placement placement();

        /**
         * Identifies the element within its scene.
         *
         * @return scene-local element ID
         * @since 1.0.0
         */
        default String id() {
            return placement().id();
        }

        /**
         * Reads the element's resolved position and dimensions.
         *
         * @return resolved element bounds
         * @since 1.0.0
         */
        default Rect bounds() {
            return placement().bounds();
        }

        /**
         * Checks the visibility key against the supplied context.
         *
         * @param context snapshot used to evaluate the element's context keys
         * @return whether the element is visible in this context
         * @since 1.0.0
         */
        default boolean shown(Context context) {
            var key = placement().visibleKey();
            return key == null || Boolean.TRUE.equals(context.get(key));
        }
    }

    /**
     * Presentation of an action index in the displayed button list.
     *
     * @param placement   resolved location and visibility of the element
     * @param kind        selected kind
     * @param buttonIndex zero-based index in the rendered action list
     * @param sprite      optional skin or icon
     * @param selectedKey boolean context key controlling selected styling, or null for unselected
     * @param enabledKey  boolean context key enabling the action, or null for enabled
     * @since 1.0.0
     */
    public record Action(
        Placement placement,
        ActionKind kind,
        int buttonIndex,
        @Nullable String sprite,
        @Nullable String selectedKey,
        @Nullable String enabledKey
    ) implements Element {
        /**
         * Creates an action projection for a rendered button.
         *
         * @param placement   resolved location and visibility of the element
         * @param kind        selected kind
         * @param buttonIndex zero-based index in the rendered action list
         * @param sprite      optional skin or icon
         * @param selectedKey boolean context key controlling selected styling, or null for unselected
         * @param enabledKey  boolean context key enabling the action, or null for enabled
         * @since 1.0.0
         */
        public Action {
            checkIndex(buttonIndex);
            Objects.requireNonNull(kind);
        }

        /**
         * Checks the visibility and enabled keys against the supplied context.
         *
         * @param context snapshot used to evaluate the element's context keys
         * @return whether the action is currently visible and enabled
         * @since 1.0.0
         */
        public boolean active(Context context) {
            return shown(context) && (enabledKey == null || Boolean.TRUE.equals(context.get(enabledKey)));
        }
    }

    /**
     * Built-in action faces.
     *
     * @since 1.0.0
     */
    public enum ActionKind {
        /**
         * Uses a standard button face.
         *
         * @since 1.0.0
         */
        BUTTON,
        /**
         * Uses a button face with an optional icon.
         *
         * @since 1.0.0
         */
        ICON_BUTTON,
        /**
         * Uses a checkbox indicator with the button label.
         *
         * @since 1.0.0
         */
        CHECKBOX,
        /**
         * Uses a tab action face with optional selected styling.
         *
         * @since 1.0.0
         */
        TAB
    }

    /**
     * Text projected from a caption or the dynamically rendered body.
     *
     * @param placement resolved location and visibility of the element
     * @param source    source declaration, image or template
     * @since 1.0.0
     */
    public record Text(
        Placement placement,
        TextSource source
    ) implements Element {
    }

    /**
     * Source of text in a resolved scene.
     *
     * @since 1.0.0
     */
    public sealed interface TextSource permits BodyText, Caption {
    }

    /**
     * Index into the rendered body after visibility and repeat expansion.
     *
     * @param bodyIndex zero-based index in the rendered body after expansion
     * @since 1.0.0
     */
    public record BodyText(
        int bodyIndex
    ) implements TextSource {
        /**
         * Selects a text entry by its rendered body index.
         *
         * @param bodyIndex zero-based index in the rendered body after expansion
         * @since 1.0.0
         */
        public BodyText {
            checkIndex(bodyIndex);
        }
    }

    /**
     * Named caption, including the built-in title.
     *
     * @param key caption identifier or the built-in title identifier
     * @since 1.0.0
     */
    public record Caption(
        String key
    ) implements TextSource {
    }

    /**
     * Item at an index in the rendered body.
     *
     * @param placement resolved location and visibility of the element
     * @param bodyIndex zero-based index in the rendered body after expansion
     * @since 1.0.0
     */
    public record ItemSlot(
        Placement placement,
        int bodyIndex
    ) implements Element {
        /**
         * Selects an item by its rendered body index.
         *
         * @param placement resolved location and visibility of the element
         * @param bodyIndex zero-based index in the rendered body after expansion
         * @since 1.0.0
         */
        public ItemSlot {
            checkIndex(bodyIndex);
        }
    }

    /**
     * Sprite drawn using the registered pack.
     *
     * @param placement resolved location and visibility of the element
     * @param sprite    pack sprite identifier
     * @since 1.0.0
     */
    public record Image(
        Placement placement,
        String sprite
    ) implements Element {
        /**
         * Creates a projection of a named pack sprite.
         *
         * @param placement resolved location and visibility of the element
         * @param sprite    pack sprite identifier
         * @since 1.0.0
         */
        public Image {
            Objects.requireNonNull(sprite, "Missing image sprite");
        }

        /**
         * Resolves a literal sprite or an explicit named animation reference.
         *
         * @param context sampled render context
         * @return selected pack sprite identifier
         * @throws NullPointerException if the referenced track has no string value in the context
         * @since 1.0.0
         */
        public String resolve(Context context) {
            if (!sprite.startsWith("@animation:")) return sprite;
            var key = "animation." + sprite.substring("@animation:".length()) + ".value";
            return Objects.requireNonNull(context.get(key, String.class), "Missing sprite track: " + key);
        }
    }

    /**
     * Background panel with an optional sprite override.
     *
     * @param placement resolved location and visibility of the element
     * @param sprite    optional background override
     * @since 1.0.0
     */
    public record Panel(
        Placement placement,
        @Nullable String sprite
    ) implements Element {
    }

    /**
     * Progress strip controlled by a numeric render context value.
     *
     * @param placement   resolved location and visibility of the element
     * @param progressKey numeric context key read when drawing the fill
     * @param sprite      optional fill sprite override
     * @since 1.0.0
     */
    public record Progress(
        Placement placement,
        String progressKey,
        @Nullable String sprite
    ) implements Element {
        /**
         * Creates a progress projection for a numeric context key.
         *
         * @param placement   resolved location and visibility of the element
         * @param progressKey numeric context key read when drawing the fill
         * @param sprite      optional fill sprite override
         * @since 1.0.0
         */
        public Progress {
            Objects.requireNonNull(progressKey, "Missing progress value");
        }
    }

    /**
     * Layout allocation without ink.
     *
     * @param placement resolved location and visibility of the element
     * @since 1.0.0
     */
    public record Spacer(
        Placement placement
    ) implements Element {
    }

    /**
     * Creates a scene with the legacy automatic body and action projection.
     *
     * @param width   width in logical pixels
     * @param height  height in logical pixels
     * @param columns column count
     * @param theme   registered theme identifier
     * @throws IllegalArgumentException if dimensions, baseline alignment, IDs or action bounds are invalid
     * @since 1.0.0
     */
    public CanvasLayout(int width, int height, int columns, String theme) {
        this(width, height, columns, theme, List.of());
    }

    /**
     * Validates a resolved scene and snapshots its element list.
     *
     * @param width    width in logical pixels
     * @param height   height in logical pixels
     * @param columns  column count
     * @param theme    registered theme identifier
     * @param elements ordered resolved elements
     * @throws IllegalArgumentException if dimensions, baseline alignment, IDs or action bounds are invalid
     * @since 1.0.0
     */
    public CanvasLayout {
        if (width < 64 || width > 512 || height < 16 || height > 512 || columns < 1 || columns > 4) {
            throw new IllegalArgumentException("Invalid canvas dimensions");
        }
        if (theme.isBlank()) throw new IllegalArgumentException("Empty Canvas theme");
        elements = List.copyOf(elements);
        if (elements.size() > 256) throw new IllegalArgumentException("Too many canvas elements");
        var ids = new HashSet<String>();
        var actions = new HashSet<Integer>();
        for (int index = 0; index < elements.size(); index++) {
            var element = elements.get(index);
            var bounds = element.bounds();
            if (!ids.add(element.id()) || bounds.x + bounds.width > width || bounds.y + bounds.height > height || bounds.y % 9 != 0) {
                throw new IllegalArgumentException("Invalid placement: " + element.id());
            }
            if (element instanceof Action action) {
                if (!actions.add(action.buttonIndex())) throw new IllegalArgumentException("Duplicate action projection: " + action.buttonIndex());
                for (int prior = 0; prior < index; prior++) {
                    var other = elements.get(prior);
                    if (other instanceof Action && bounds.intersects(other.bounds())) {
                        throw new IllegalArgumentException("Overlapping actions: " + element.id() + " and " + other.id());
                    }
                }
            }
        }
    }

    private static void checkIndex(int index) {
        if (index < 0 || index > 1023) throw new IllegalArgumentException("Invalid canvas projection index");
    }
}
