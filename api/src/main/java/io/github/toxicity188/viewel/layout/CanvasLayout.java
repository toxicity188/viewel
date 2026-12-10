package io.github.toxicity188.viewel.layout;

import io.github.toxicity188.viewel.render.Presentation;

import io.github.toxicity188.lexel.context.Context;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;

/**
 * Resolved scene in logical GUI pixels. Element origins must align to the nine-pixel text baseline.
 *
 * @param width scene width
 * @param height scene height
 * @param columns action columns for a scene without explicit elements
 * @param theme renderer-owned theme identifier
 * @param elements ordered immutable scene elements
 */
public record CanvasLayout(int width, int height, int columns, String theme, List<Element> elements) {
    /** Half-open rectangle shared by paint and interaction. */
    public record Rect(int x, int y, int width, int height) {
        public Rect {
            if (x < 0 || y < 0 || width < 1 || height < 1 || x > 512 || y > 512 || width > 512 || height > 512) {
                throw new IllegalArgumentException("Invalid canvas bounds");
            }
        }

        public boolean contains(int px, int py) {
            return px >= x && px < x + width && py >= y && py < y + height;
        }

        public boolean intersects(Rect other) {
            return x < other.x + other.width && other.x < x + width && y < other.y + other.height && other.y < y + height;
        }
    }

    /** Placement and optional boolean visibility key shared by scene elements. */
    public record Placement(String id, Rect bounds, @Nullable String visibleKey, Alignment alignment) {
        public Placement {
            if (id.isBlank()) throw new IllegalArgumentException("Empty Canvas element ID");
            Objects.requireNonNull(bounds);
            Objects.requireNonNull(alignment);
        }
    }

    /** Horizontal placement of ink within element bounds. */
    public enum Alignment { START, CENTER, END }

    /** One operation in the Canvas scene. */
    public sealed interface Element permits Action, Text, ItemSlot, Image, Panel, Progress, Spacer {
        Placement placement();

        /** @return scene-local element ID */
        default String id() { return placement().id(); }

        /** @return resolved element bounds */
        default Rect bounds() { return placement().bounds(); }

        /** @return whether the element is visible in this context */
        default boolean shown(Context context) {
            var key = placement().visibleKey();
            return key == null || Boolean.TRUE.equals(context.get(key));
        }
    }

    /** Presentation of an action index in the displayed button list. */
    public record Action(Placement placement, ActionKind kind, int buttonIndex, @Nullable String sprite,
                         @Nullable String selectedKey, @Nullable String enabledKey) implements Element {
        public Action {
            checkIndex(buttonIndex);
            Objects.requireNonNull(kind);
        }

        /** @return whether the action is currently visible and enabled */
        public boolean active(Context context) {
            return shown(context) && (enabledKey == null || Boolean.TRUE.equals(context.get(enabledKey)));
        }
    }

    /** Built-in action faces. */
    public enum ActionKind { BUTTON, ICON_BUTTON, CHECKBOX, TAB }

    /** Text projected from a caption or the dynamically rendered body. */
    public record Text(Placement placement, TextSource source) implements Element {}

    /** Source of text in a resolved scene. */
    public sealed interface TextSource permits BodyText, Caption {}
    /** Index into the rendered body after visibility and repeat expansion. */
    public record BodyText(int bodyIndex) implements TextSource {
        public BodyText { checkIndex(bodyIndex); }
    }
    /** Named caption, including the built-in title. */
    public record Caption(String key) implements TextSource {}

    /** Item at an index in the rendered body. */
    public record ItemSlot(Placement placement, int bodyIndex) implements Element {
        public ItemSlot { checkIndex(bodyIndex); }
    }

    /** Sprite drawn using the registered pack. */
    public record Image(Placement placement, String sprite) implements Element {
        public Image { Objects.requireNonNull(sprite, "Missing image sprite"); }
    }

    /** Background panel with an optional sprite override. */
    public record Panel(Placement placement, @Nullable String sprite) implements Element {}

    /** Progress strip controlled by a numeric render context value. */
    public record Progress(Placement placement, String progressKey, @Nullable String sprite) implements Element {
        public Progress { Objects.requireNonNull(progressKey, "Missing progress value"); }
    }

    /** Layout allocation without ink. */
    public record Spacer(Placement placement) implements Element {}

    /** Creates a scene with the legacy automatic body and action projection. */
    public CanvasLayout(int width, int height, int columns, String theme) {
        this(width, height, columns, theme, List.of());
    }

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