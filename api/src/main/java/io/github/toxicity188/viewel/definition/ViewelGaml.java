/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.definition;

import io.github.toxicity188.gaml.Gaml;
import io.github.toxicity188.gaml.GamlBuilder;
import io.github.toxicity188.gaml.adapter.DeserializationContext;
import io.github.toxicity188.gaml.adapter.SerializationContext;
import io.github.toxicity188.gaml.adapter.TypeAdapter;
import io.github.toxicity188.gaml.adapter.TypeAdapterFactory;
import io.github.toxicity188.gaml.adapter.YamlDeserializer;
import io.github.toxicity188.gaml.annotation.YamlNullable;
import io.github.toxicity188.gaml.reflect.TypeToken;
import io.github.toxicity188.gaml.tree.YamlElement;
import io.github.toxicity188.gaml.tree.YamlMapping;
import io.github.toxicity188.gaml.tree.YamlNull;
import io.github.toxicity188.gaml.tree.YamlScalar;
import io.github.toxicity188.itemel.gaml.ItemelGaml;
import io.github.toxicity188.lexel.gaml.LexelGaml;
import io.github.toxicity188.viewel.Viewel;
import io.github.toxicity188.viewel.internal.CanvasCompiler;
import io.github.toxicity188.viewel.layout.CanvasLayout;
import io.github.toxicity188.viewel.view.ViewTemplate;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Function;

import static io.github.toxicity188.viewel.definition.ViewDefinition.*;

/**
 * Registers Gaml codecs for the version-one declaration schema.
 *
 * @since 1.0.0
 */
public final class ViewelGaml {
    private ViewelGaml() {
    }

    /**
     * Starts a strict declaration binder with Viewel, Lexel and Itemel source adapters.
     * Add application adapters before creating the shared binder. No engine is required.
     *
     * @return a new builder for declaration data
     * @since 1.0.0
     */
    public static GamlBuilder builder() {
        return registerDefinitions(ItemelGaml.registerDefinitions(LexelGaml.registerDefinitions(new GamlBuilder())));
    }

    /**
     * Registers declaration adapters and enables strict record binding.
     *
     * @param builder builder to configure
     * @return the supplied builder
     * @since 1.0.0
     */
    public static GamlBuilder registerDefinitions(GamlBuilder builder) {
        var bodies = Map.<String, Class<? extends Body>>of("text", Text.class, "item", ItemBody.class,
            "include", Include.class, "repeat", Repeat.class, "animation", Animation.class, "track", Track.class, "tween", Tween.class);
        var inputs = Map.<String, Class<? extends Input>>of("text", TextInput.class, "boolean", BooleanInput.class,
            "number-range", NumberInput.class, "single-option", ChoiceInput.class);
        var actions = Map.<String, Class<? extends Action>>of("submit", Submit.class, "sequence", Sequence.class,
            "set-state", SetState.class, "remove-state", RemoveState.class, "push", Push.class, "replace", Replace.class,
            "callback", Callback.class, "message", Message.class, "sound", Sound.class, "animation", Playback.class);
        return builder.failOnUnknownProperties()
            .registerTypeAdapterFactory(tagged(Body.class, bodies))
            .registerTypeAdapterFactory(tagged(Input.class, inputs))
            .registerTypeAdapterFactory(variant(Action.class, (node, type, context) -> {
                var fields = node.asMapping();
                var tag = tag(fields);
                if (actions.containsKey(tag)) return readTagged(fields, actions.get(tag), context);
                var simple = Simple.fromWireName(tag);
                if (simple == null) return new Extension(readProvider(node, false));
                if (fields.size() != 1) throw new IllegalArgumentException("Unexpected fields for " + tag);
                return simple;
            }, (gaml, value) -> switch (value) {
                case Simple simple -> withTag(new YamlMapping(), wire(simple));
                case Extension extension -> writeProvider(extension.provider());
                default -> writeTagged(gaml, value, actions);
            }))
            .registerTypeAdapterFactory(variant(Button.class, (node, type, context) -> node.asMapping().contains("preset")
                ? context.deserialize(node, PresetButton.class) : context.deserialize(node, ActionButton.class),
                (gaml, value) -> gaml.toYamlTree(value, value.getClass())))
            .registerTypeAdapterFactory(variant(TextValue.class, (node, type, context) -> node instanceof YamlScalar
                ? new Literal(context.deserialize(node, String.class)) : context.deserialize(node, Reference.class),
                (gaml, value) -> switch (value) {
                    case Literal literal -> new YamlScalar(literal.value());
                    case Reference reference -> gaml.toYamlTree(reference, Reference.class);
                }))
            .registerDeserializer(Provider.class, (node, type, context) -> readProvider(node, true))
            .registerSerializer(Provider.class, (value, type, context) ->
                value == null ? new YamlNull() : writeProvider(value))
            .registerDeserializer(Item.class, (node, type, context) -> {
                node.asMapping();
                return new Item(readProvider(node, true));
            })
            .registerSerializer(Item.class, (value, type, context) ->
                value == null ? new YamlNull() : writeProvider(value.provider()))
            .registerDeserializer(Scalar.class, (node, type, context) -> new Scalar(node.asScalar().value()))
            .registerSerializer(Scalar.class, (value, type, context) ->
                value == null ? new YamlNull() : context.serialize(value.value(), value.value().getClass()))
            .registerTypeAdapterFactory(variant(CanvasDefinition.Node.class, (node, type, context) ->
                node.asMapping().contains("children") ? context.deserialize(node, CanvasDefinition.Group.class)
                    : readWidget(node.asMapping(), context),
                (gaml, value) -> switch (value) {
                    case CanvasDefinition.Widget widget -> writeWidget(gaml, widget);
                    case CanvasDefinition.Group group -> gaml.toYamlTree(group, CanvasDefinition.Group.class);
                }))
            .registerSerializer(CanvasLayout.class, (value, type, context) ->
                value == null ? new YamlNull() : CanvasCodec.encode(value))
            .registerDeserializer(CanvasLayout.class, (node, type, context) -> {
                var scene = node.asMapping().deepCopy();
                var theme = scene.remove("theme");
                return CanvasCompiler.compile(Objects.requireNonNull(context.deserialize(scene, CanvasDefinition.class)),
                    theme == null ? "rpg" : theme.asScalar().asString());
            });
    }

    /**
     * Decodes a template using the same configured compiler as direct view parsing.
     *
     * @param builder  builder to configure
     * @param compiler configured compiler, such as an engine's parse method
     * @param token    exact generic template type
     * @param <P>      player type
     * @param <I>      item type
     * @return the supplied builder
     * @since 1.0.0
     */
    public static <P, I> GamlBuilder registerTemplates(
        GamlBuilder builder,
        Function<ViewDefinition, ViewTemplate<P, I>> compiler,
        TypeToken<ViewTemplate<P, I>> token
    ) {
        return builder.registerDeserializer(token, (node, type, context) ->
            compiler.apply(context.deserialize(node, ViewDefinition.class)));
    }

    /**
     * Binds inline templates in application records and collections using an existing engine.
     * Configure declaration adapters first. Each decoded template is fixed across reloads.
     *
     * @param builder builder with declaration adapters
     * @param engine configured engine retained by the deserializer
     * @param token exact generic template type
     * @param <P> player type
     * @param <I> item type
     * @return the supplied builder
     * @since 1.0.0
     */
    public static <P, I> GamlBuilder registerTemplates(
        GamlBuilder builder,
        Viewel<P, I> engine,
        TypeToken<ViewTemplate<P, I>> token
    ) {
        return registerTemplates(builder, engine::parse, token);
    }

    private static <T> TypeAdapterFactory tagged(Class<T> base, Map<String, Class<? extends T>> types) {
        return variant(base, (node, token, context) -> {
            var fields = node.asMapping();
            var tag = tag(fields);
            var type = types.get(tag);
            if (type == null) throw new IllegalArgumentException("Unknown type: " + tag);
            return readTagged(fields, type, context);
        }, (gaml, value) -> writeTagged(gaml, value, types));
    }

    // A separate write on the same binder preserves host adapters without revisiting the active
    // object through SerializationContext, which Gaml treats as a cycle.
    private static <T> TypeAdapterFactory variant(
        Class<T> base,
        YamlDeserializer<T> reader,
        BiFunction<Gaml, T, YamlElement> writer
    ) {
        return new TypeAdapterFactory() {
            @Override
            @SuppressWarnings("unchecked") // Only the exact base type uses this adapter.
            public <R> @Nullable TypeAdapter<R> create(@NotNull Gaml gaml, @NotNull TypeToken<R> type) {
                if (type.getType() != base) return null;
                return (TypeAdapter<R>) new TypeAdapter<T>() {
                    @Override
                    public @Nullable T read(@NotNull YamlElement node, @NotNull DeserializationContext context) {
                        return reader.deserialize(node, base, context);
                    }

                    @Override
                    public @NotNull YamlElement write(@Nullable T value, @NotNull SerializationContext context) {
                        return value == null ? new YamlNull() : writer.apply(gaml, value);
                    }
                };
            }
        };
    }

    private static <T> T readTagged(YamlMapping fields, Class<? extends T> type, DeserializationContext context) {
        var payload = fields.deepCopy();
        payload.remove("type");
        return context.deserialize(payload, type);
    }

    private static <T> YamlElement writeTagged(Gaml gaml, T value, Map<String, Class<? extends T>> types) {
        var tag = types.entrySet().stream().filter(entry -> entry.getValue() == value.getClass())
            .findFirst().orElseThrow().getKey();
        return withTag(gaml.toYamlTree(value, value.getClass()).asMapping(), tag);
    }

    private static final Set<String> PLACEMENT = Set.of(
        "id", "x", "y", "width", "height", "margin", "anchor", "visible", "align");

    private static CanvasDefinition.Widget readWidget(YamlMapping fields, DeserializationContext context) {
        String type = tag(fields);
        var projectionFields = fields.deepCopy();
        var placement = new YamlMapping();
        for (var key : PLACEMENT) {
            var value = projectionFields.remove(key);
            if (value != null) {
                placement.put(key, value);
            }
        }
        CanvasDefinition.Projection projection;
        switch (type) {
            case "button", "icon-button", "checkbox", "tab" -> projection = context.deserialize(projectionFields, CanvasDefinition.Action.class);
            default -> {
                projectionFields.remove("type");
                var shape = switch (type) {
                    case "text" -> CanvasDefinition.Text.class;
                    case "item-slot" -> CanvasDefinition.Item.class;
                    case "image" -> CanvasDefinition.Image.class;
                    case "panel" -> CanvasDefinition.Panel.class;
                    case "progress" -> CanvasDefinition.Progress.class;
                    case "spacer" -> CanvasDefinition.Spacer.class;
                    default -> throw new IllegalArgumentException("Unknown Canvas widget: " + type);
                };
                projection = context.deserialize(projectionFields, shape);
            }
        }
        var geometry = Objects.requireNonNull(context.<WidgetPlacement>deserialize(placement, WidgetPlacement.class));
        return new CanvasDefinition.Widget(geometry.id(), geometry.x(), geometry.y(), geometry.width(), geometry.height(),
            geometry.margin(), geometry.anchor(), geometry.visible(), geometry.align(), projection);
    }

    /**
     * Common Canvas geometry fields used by the flattened YAML widget codec.
     *
     * @param id      optional element ID
     * @param x       optional horizontal offset
     * @param y       optional vertical offset
     * @param width   optional width override
     * @param height  optional height override
     * @param margin  optional outer inset
     * @param anchor  optional container anchor
     * @param visible optional visibility context key
     * @param align   optional horizontal ink alignment
     * @since 1.0.0
     */
    @ApiStatus.Internal
    public record WidgetPlacement(
        @YamlNullable @Nullable String id,
        @YamlNullable @Nullable Integer x,
        @YamlNullable @Nullable Integer y,
        @YamlNullable @Nullable Integer width,
        @YamlNullable @Nullable Integer height,
        @YamlNullable @Nullable Integer margin,
        @YamlNullable @Nullable String anchor,
        @YamlNullable @Nullable String visible,
        @YamlNullable @Nullable String align
    ) {
    }

    private static YamlMapping writeWidget(Gaml gaml, CanvasDefinition.Widget widget) {
        var placement = new WidgetPlacement(widget.id(), widget.x(), widget.y(), widget.width(), widget.height(),
            widget.margin(), widget.anchor(), widget.visible(), widget.align());
        var mapping = gaml.toYamlTree(placement, WidgetPlacement.class).asMapping();
        var projection = widget.projection();
        gaml.toYamlTree(projection, projection.getClass()).asMapping().forEach(entry ->
            mapping.put(entry.getKey(), entry.getValue().deepCopy()));
        var type = switch (projection) {
            case CanvasDefinition.Action action -> action.type();
            case CanvasDefinition.Text ignored -> "text";
            case CanvasDefinition.Item ignored -> "item-slot";
            case CanvasDefinition.Image ignored -> "image";
            case CanvasDefinition.Panel ignored -> "panel";
            case CanvasDefinition.Progress ignored -> "progress";
            case CanvasDefinition.Spacer ignored -> "spacer";
        };
        return withTag(mapping, type);
    }

    private static Provider readProvider(YamlElement node, boolean defaultAllowed) {
        if (defaultAllowed && (!(node instanceof YamlMapping mapping) || !mapping.contains("type"))) {
            return new Provider(null, node);
        }
        var fields = node.asMapping().deepCopy();
        var tag = tag(fields);
        fields.remove("type");
        return new Provider(tag, fields);
    }

    private static YamlElement writeProvider(Provider provider) {
        var payload = provider.payload();
        return provider.type() == null ? payload : withTag(payload.asMapping(), provider.type());
    }

    private static YamlMapping withTag(YamlMapping payload, String tag) {
        payload.put("type", new YamlScalar(tag));
        return payload;
    }

    private static String tag(YamlMapping fields) {
        var node = Objects.requireNonNull(fields.get("type"), "Missing type");
        if (node.asScalar().value() instanceof String text) return text;
        throw new IllegalArgumentException("Expected type string");
    }

    private static String wire(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT).replace('_', '-');
    }
}
