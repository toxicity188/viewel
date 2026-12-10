package io.github.toxicity188.viewel.definition;

import io.github.toxicity188.gaml.annotation.YamlNullable;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.jetbrains.annotations.Nullable;

/**
 * Source dimensions and nodes of a Canvas scene. Layout is resolved during compilation.
 *
 * @param width logical width in pixels
 * @param height logical height in pixels
 * @param columns number of action columns
 * @param elements ordered scene nodes
 * @param captions named text provider references
 */
public record CanvasDefinition(Integer width, Integer height, @YamlNullable @Nullable Integer columns, @YamlNullable List<Node> elements,
                               @YamlNullable Map<String,ViewDefinition.Provider> captions) {
    public CanvasDefinition {
        Objects.requireNonNull(width, "Missing Canvas width");
        Objects.requireNonNull(height, "Missing Canvas height");
        elements = ViewDefinition.list(elements);
        captions = ViewDefinition.map(captions);
    }

    /** Common placement fields shared by widgets and containers. */
    public sealed interface Node permits Widget, Group {
        @YamlNullable @Nullable Integer x();
        @YamlNullable @Nullable Integer y();
        @YamlNullable @Nullable Integer width();
        @YamlNullable @Nullable Integer height();
        @YamlNullable @Nullable Integer margin();
        @YamlNullable @Nullable String anchor();
    }

    /** A positioned element and its typed source of ink or interaction. */
    public record Widget(@YamlNullable @Nullable String id, @YamlNullable @Nullable Integer x,
                         @YamlNullable @Nullable Integer y, @YamlNullable @Nullable Integer width,
                         @YamlNullable @Nullable Integer height, @YamlNullable @Nullable Integer margin,
                         @YamlNullable @Nullable String anchor, @YamlNullable @Nullable String visible,
                         @YamlNullable @Nullable String align, Projection projection) implements Node {
        public Widget { Objects.requireNonNull(projection); }
    }

    /** The supported sources for an explicitly positioned element. */
    public sealed interface Projection permits Action, Text, Item, Image, Panel, Progress, Spacer {}

    /** Button projection and optional state-driven appearance. */
    public record Action(String type, @YamlNullable @Nullable Integer index, @YamlNullable @Nullable String sprite,
                         @YamlNullable @Nullable String value, @YamlNullable @Nullable String enabled) implements Projection {}
    /** Caption name or rendered body index. */
    public record Text(@YamlNullable @Nullable Integer index, @YamlNullable @Nullable String value) implements Projection {}
    /** Rendered body index for an item icon. */
    public record Item(@YamlNullable @Nullable Integer index) implements Projection {}
    /** Pack sprite. */
    public record Image(String sprite) implements Projection {}
    /** Panel with an optional pack sprite override. */
    public record Panel(@YamlNullable @Nullable String sprite) implements Projection {}
    /** Value key and optional fill sprite. */
    public record Progress(String value, @YamlNullable @Nullable String sprite) implements Projection {}
    /** Area without ink. */
    public record Spacer() implements Projection {}

    /** A positioned container that arranges its children in encounter order. */
    public record Group(String type, @YamlNullable @Nullable Integer x, @YamlNullable @Nullable Integer y, @YamlNullable @Nullable Integer width,
                        @YamlNullable @Nullable Integer height, @YamlNullable @Nullable Integer margin, @YamlNullable @Nullable String anchor,
                        @YamlNullable @Nullable Integer padding, @YamlNullable @Nullable Integer gap, @YamlNullable @Nullable Integer columns,
                        List<Node> children) implements Node {
        public Group { children = List.copyOf(children); }
    }
}
