/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.paper;

import io.github.toxicity188.lexel.context.Context;
import io.github.toxicity188.viewel.layout.CanvasLayout;
import io.github.toxicity188.viewel.pack.BitmapFont;
import io.github.toxicity188.viewel.pack.FontMetrics;
import io.github.toxicity188.viewel.pack.MeasuredComponent;
import io.github.toxicity188.viewel.view.ViewContent;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ObjectComponent;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.object.SpriteObjectContents;

import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.*;

/**
 * Host-owned font mapping for a specific pack revision. No network or file IO in rendering.
 *
 * @param revision      host-provided resource-pack revision
 * @param applied       predicate for the player having applied this exact pack revision
 * @param sprite        sprite lookup for the registered pack
 * @param space         function that encodes signed horizontal advances
 * @param itemIcon      renderer of an item's glyph component
 * @param iconAdvance   measurement of an icon's horizontal advance
 * @param sizedItemIcon renderer of an item icon at a requested height
 * @param theme         registered theme identifier
 * @since 1.0.0
 */
public record PaperCanvas(
    String revision,
    Predicate<Player> applied,
    Function<String, Component> sprite,
    IntFunction<Component> space,
    Function<ItemStack, Component> itemIcon,
    ToIntFunction<Component> iconAdvance,
    BiFunction<ItemStack, Integer, Component> sizedItemIcon,
    String theme
) {
    /**
     * Creates a revision-scoped mapping for the RPG theme.
     *
     * @param revision      host-provided resource-pack revision
     * @param applied       predicate for the player having applied this exact pack revision
     * @param sprite        sprite lookup for the registered pack
     * @param space         function that encodes signed horizontal advances
     * @param itemIcon      renderer of an item's glyph component
     * @param iconAdvance   measurement of an icon's horizontal advance
     * @param sizedItemIcon renderer of an item icon at a requested height
     * @since 1.0.0
     */
    public PaperCanvas(
        String revision,
        Predicate<Player> applied,
        Function<String, Component> sprite,
        IntFunction<Component> space,
        Function<ItemStack, Component> itemIcon,
        ToIntFunction<Component> iconAdvance,
        BiFunction<ItemStack, Integer, Component> sizedItemIcon
    ) {
        this(revision, applied, sprite, space, itemIcon, iconAdvance, sizedItemIcon, "rpg");
    }

    /**
     * Creates an RPG pack mapping using the same item icon at all requested sizes.
     *
     * @param revision    host-provided resource-pack revision
     * @param applied     predicate for the player having applied this exact pack revision
     * @param sprite      sprite lookup for the registered pack
     * @param space       function that encodes signed horizontal advances
     * @param itemIcon    renderer of an item's glyph component
     * @param iconAdvance measurement of an icon's horizontal advance
     * @since 1.0.0
     */
    public PaperCanvas(
        String revision,
        Predicate<Player> applied,
        Function<String, Component> sprite,
        IntFunction<Component> space,
        Function<ItemStack, Component> itemIcon,
        ToIntFunction<Component> iconAdvance
    ) {
        this(revision, applied, sprite, space, itemIcon, iconAdvance, (item, _) -> itemIcon.apply(item));
    }

    /**
     * Creates a revision-scoped mapping from Canvas primitives to pack glyphs.
     *
     * @param revision      host-provided resource-pack revision
     * @param applied       predicate for the player having applied this exact pack revision
     * @param sprite        sprite lookup for the registered pack
     * @param space         function that encodes signed horizontal advances
     * @param itemIcon      renderer of an item's glyph component
     * @param iconAdvance   measurement of an icon's horizontal advance
     * @param sizedItemIcon renderer of an item icon at a requested height
     * @param theme         registered theme identifier
     * @since 1.0.0
     */
    public PaperCanvas {
        if (Objects.requireNonNull(theme).isBlank()) throw new IllegalArgumentException("Empty Canvas theme");
        Objects.requireNonNull(revision);
        Objects.requireNonNull(applied);
        Objects.requireNonNull(sprite);
        Objects.requireNonNull(space);
        Objects.requireNonNull(itemIcon);
        Objects.requireNonNull(iconAdvance);
        Objects.requireNonNull(sizedItemIcon);
    }

    /**
     * Sized resolver returning an icon's logical rectangle and cursor advance.
     *
     * @since 1.0.0
     */
    @FunctionalInterface
    public interface MeasuredIcons extends SizedIcons {
        @Override
        Icon resolve(ItemStack item, int height);
    }

    /**
     * Resolves an item to any measured component, including a pre-rendered raster.
     * Invoked on the player's owner thread. The engine may request a smaller icon.
     *
     * @since 1.0.0
     */
    @FunctionalInterface
    public interface SizedIcons extends BiFunction<ItemStack, Integer, Component> {
        /**
         * Resolves an owned stack at the requested logical height.
         *
         * @param item owned item copy
         * @param height requested logical height
         * @return resolved icon and measurements
         * @since 1.0.0
         */
        MeasuredComponent resolve(ItemStack item, int height);

        @Override
        default Component apply(ItemStack item, Integer height) {
            return resolve(item, height).component();
        }
    }

    /**
     * Rendered item with its logical dimensions and signed horizontal cursor advance.
     *
     * @param component styled content
     * @param width reserved width in logical pixels
     * @param height reserved height in logical pixels
     * @param advance final horizontal cursor displacement
     * @since 1.0.0
     */
    public record Icon(
        Component component,
        int width,
        int height,
        int advance
    ) implements MeasuredComponent {}

    private MeasuredComponent resolveIcon(ItemStack item, int height) {
        if (sizedItemIcon instanceof SizedIcons measured) return measured.resolve(item, height);
        var component = sizedItemIcon.apply(item, height);
        int advance = iconAdvance.applyAsInt(component);
        return new Icon(component, Math.max(1, advance - 1), height, advance);
    }

    List<DialogBody> paint(CanvasLayout layout, ViewContent<Player, ItemStack> view, Context context, IntFunction<ClickEvent<?>> bind, Function<String, Component> caption) {
        if (!layout.elements().isEmpty()) return List.of(scene(layout, view, context, bind, caption));
        var body = new ArrayList<DialogBody>();
        int width = layout.width();
        var brass = TextColor.color(0xe2c189);
        body.add(DialogBody.plainMessage(Component.empty().append(sprite.apply("panel")).append(Component.text("  ")).append(view.title().colorIfAbsent(brass))
            .append(Component.text("  ")).append(sprite.apply("panel")), width));
        for (var element : view.body()) {
            Component line = switch (element) {
                case ViewContent.Text<ItemStack> t -> t.component().colorIfAbsent(TextColor.color(0xffedcf));
                case ViewContent.Item<ItemStack> i -> {
                    var owned = i.value().clone();
                    if (owned.isEmpty()) throw new IllegalArgumentException("Empty item body");
                    yield Component.empty().append(itemIcon.apply(owned)).append(Component.text("  ")).append(owned.displayName())
                        .append(owned.getAmount() > 1 ? Component.text(" ×" + owned.getAmount()) : Component.empty())
                        .hoverEvent(owned.asHoverEvent());
                }
            };
            body.add(DialogBody.plainMessage(line, width));
        }
        if (!view.inputs().isEmpty()) return List.copyOf(body);
        for (int start = 0; start < view.buttons().size(); start += layout.columns()) {
            var row = Component.text();
            for (int index = start; index < Math.min(start + layout.columns(), view.buttons().size()); index++) {
                var button = view.buttons().get(index);
                if (index > start) {
                    row.append(Component.text("    "));
                }
                var face = Component.text().append(sprite.apply("button")).append(Component.text(" "))
                    .append(button.label().colorIfAbsent(brass)).append(Component.text(" ")).append(sprite.apply("button")).build()
                    .clickEvent(bind.apply(index)).hoverEvent(HoverEvent.showText(button.tooltip() == null ? button.label() : button.tooltip()));
                row.append(face);
            }
            body.add(DialogBody.plainMessage(row.build(), width));
        }
        return List.copyOf(body);
    }

    private record Run(
        int x,
        int width,
        Component component
    ) {
    }

    /**
     * Optional revision-scoped lookup for precompiled display sizes and button skins.
     *
     * @since 1.0.0
     */
    public interface SpriteCatalog extends Function<String, Component> {
        /**
         * Supplies the font metrics used to lay out text for this pack revision.
         * The default uses the Minecraft 26.4 default font metrics.
         *
         * @return the immutable font metrics for this catalog
         * @since 1.0.0
         */
        default FontMetrics fontMetrics() {
            return FontMetrics.vanilla26_4();
        }

        /**
         * Checks whether an exact sprite is present in the pack mapping.
         *
         * @param name sprite ID
         * @return whether the sprite is present
         * @since 1.0.0
         */
        boolean contains(String name);

        /**
         * Resolves a dynamic image for the displayed session snapshot. A null result
         * delegates to the static sprite. Oversized measured images leave the box empty.
         *
         * @param name resolved sprite ID for this frame
         * @param bounds requested Canvas rectangle
         * @param context displayed session context
         * @return measured content, or null for a static sprite
         * @since 1.0.0
         */
        default @Nullable MeasuredComponent measured(String name, CanvasLayout.Rect bounds, Context context) {
            return null;
        }

        /**
         * Supplies the caption font for the first line of an 18-pixel Canvas button.
         *
         * @return the font key, or null to keep the caption's existing font
         * @since 1.0.0
         */
        default @Nullable Key buttonFont() {
            return null;
        }

        /**
         * Styles a native form action label for this pack revision.
         *
         * @param label native action label
         * @return the styled label
         * @since 1.0.0
         */
        default Component formButton(Component label) {
            return label;
        }

        /**
         * Selects an available height-specific sprite or the base sprite.
         *
         * @param name   base sprite ID
         * @param height desired height in GUI pixels
         * @return the chosen sprite component
         * @since 1.0.0
         */
        default Component atHeight(String name, int height) {
            String variant = name + "_" + height;
            return apply(contains(variant) ? variant : name);
        }
    }

    private static final Set<Integer> FITTED = Set.of(79, 88, 102, 104, 154, 157, 159);
    private int measure(Component text) {
        return (int) Math.ceil(fontMetrics().advance(text));
    }

    private FontMetrics fontMetrics() {
        return sprite instanceof SpriteCatalog catalog ? catalog.fontMetrics() : FontMetrics.vanilla26_4();
    }

    private DialogBody scene(CanvasLayout layout, ViewContent<Player, ItemStack> view, Context context, IntFunction<ClickEvent<?>> bind, Function<String, Component> caption) {
        var lines = new TreeMap<Integer, List<Run>>();
        for (var e : layout.elements()) {
            if (!e.shown(context)) {
                continue;
            }
            var r = e.bounds();
            Component face;
            int advance;
            int visualWidth = -1;
            if (e instanceof CanvasLayout.Action action) {
                if (!view.inputs().isEmpty()) {
                    continue;
                }
                if (action.buttonIndex() >= view.buttons().size()) {
                    continue;
                }
                var button = view.buttons().get(action.buttonIndex());
                boolean enabled = action.active(context);
                var style = enabled ? (action.kind() == CanvasLayout.ActionKind.BUTTON && "danger".equals(action.sprite()) ? "danger" : "button") : "disabled";
                if (enabled && action.selectedKey() != null && Boolean.TRUE.equals(context.get(action.selectedKey()))) {
                    style = "selected";
                }
                var click = enabled ? bind.apply(action.buttonIndex()) : null;
                var buttonFont = r.height() == 18 && sprite instanceof SpriteCatalog catalog ? catalog.buttonFont() : null;
                for (int dy = 0; dy < r.height(); dy += 9) {
                    boolean fitted = r.height() == 18 && (sprite instanceof SpriteCatalog catalog ?
                        catalog.contains(style + "_face_" + r.width()) && catalog.contains("hit_" + r.width()) : FITTED.contains(r.width()));
                    var skin = fitted ? Component.empty().append(sprite.apply((dy == 0 ? style + "_face_" : "hit_") + r.width())).append(space.apply(-1)) : tile(style, r.width());
                    var strip = Component.text().append(skin);
                    if (dy == (buttonFont == null ? (r.height() / 18) * 9 : 0)) {
                        var label = buttonFont == null ? button.label() : Component.empty().font(buttonFont).append(button.label());
                        int labelWidth = measure(label);
                        if (action.kind() == CanvasLayout.ActionKind.ICON_BUTTON && action.sprite() != null) {
                            var icon = sprite.apply(action.sprite());
                            label = Component.empty().append(icon).append(space.apply(2)).append(label);
                            labelWidth += iconAdvance.applyAsInt(icon) + 2;
                        } else if (action.kind() == CanvasLayout.ActionKind.CHECKBOX) {
                            String prefix = style.equals("selected") ? "[x] " : "[ ] ";
                            label = Component.text(prefix).append(label);
                            labelWidth += measure(Component.text(prefix));
                        }
                        if (labelWidth > r.width() - 4) {
                            label = fontMetrics().ellipsize(label, r.width() - 4);
                            labelWidth = measure(label);
                        }
                        int lead = (r.width() - labelWidth) / 2;
                        strip.append(space.apply(lead - r.width())).append(label.colorIfAbsent(TextColor.color(0xffe9bb)))
                            .append(space.apply(r.width() - lead - labelWidth));
                    }
                    // Compact the complete hit strip without walking unrelated raster and item trees.
                    var tooltip = button.tooltip() == null ? button.label() : button.tooltip();
                    var content = strip.clickEvent(click).hoverEvent(HoverEvent.showText(tooltip)).build().compact();
                    add(lines, r.y() + dy, new Run(r.x(), r.width(), content));
                }
                continue;
            }
            switch (e) {
                case CanvasLayout.Panel panel -> {
                    face = panel.sprite() == null ? Component.empty().append(sprite.apply("journal_left")).append(space.apply(-1))
                        .append(sprite.apply("journal_right")) : sprite.apply(panel.sprite());
                    advance = panel.sprite() == null ? 353 : iconAdvance.applyAsInt(face);
                }
                case CanvasLayout.Image image -> {
                    String name = image.resolve(context);
                    var measured = sprite instanceof SpriteCatalog catalog ? catalog.measured(name, r, context) : null;
                    if (measured != null) {
                        if (!fits(measured, r.width(), r.height(), 0)) {
                            continue;
                        }
                        face = measured.component();
                        advance = measured.advance();
                        visualWidth = measured.width();
                        break;
                    }
                    face = sprite instanceof SpriteCatalog catalog ? catalog.atHeight(name, r.height()) : sprite.apply(name);
                    // Vanilla GUI atlas objects each advance eight pixels, including animated sprites.
                    if (!face.children().isEmpty() && face instanceof TextComponent text && text.content().isEmpty()
                        && face.children().stream().allMatch(child -> child instanceof ObjectComponent object
                            && object.contents() instanceof SpriteObjectContents)) {
                        advance = face.children().size() * 8;
                    } else {
                        advance = iconAdvance.applyAsInt(face);
                    }
                }
                case CanvasLayout.Spacer ignored -> {
                    continue;
                }
                case CanvasLayout.Progress progress -> {
                    var n = context.get(progress.progressKey(), Number.class);
                    int fill = n == null ? 0 : (int) Math.round(r.width() * Math.clamp(n.doubleValue(), 0, 1));
                    face = Component.empty().append(tile(progress.sprite() == null ? "progress" : progress.sprite(), fill))
                        .append(tile("track", r.width() - fill)).compact();
                    advance = r.width();
                }
                case CanvasLayout.ItemSlot(_, int index) -> {
                    if (index >= view.body().size() || !(view.body().get(index) instanceof ViewContent.Item<ItemStack>(var stack))) {
                        continue;
                    }
                    if (stack.isEmpty()) throw new IllegalArgumentException("Empty item body");
                    var count = stack.getAmount() > 1 ? Component.text(" ×" + stack.getAmount()) : Component.empty();
                    var owned = stack.clone();
                    int suffix = measure(count);
                    var icon = fitIcon(h -> resolveIcon(owned, h), r.width(), r.height(), suffix);
                    if (icon == null) {
                        continue;
                    }
                    int countStart = suffix == 0 ? icon.advance() : Math.max(icon.width(), icon.advance());
                    var item = Component.text().append(icon.component());
                    if (countStart != icon.advance()) {
                        item.append(space.apply(countStart - icon.advance()));
                    }
                    face = item.append(count).build().hoverEvent(stack.asHoverEvent());
                    advance = countStart + suffix;
                    visualWidth = suffix == 0 ? icon.width() : advance;
                }
                case CanvasLayout.Text text -> {
                    if (text.source() instanceof CanvasLayout.Caption(var key)) {
                        face = key.equals("title") ? view.title() : caption.apply(key);
                    } else if (text.source() instanceof CanvasLayout.BodyText(var index) && index < view.body().size()
                        && view.body().get(index) instanceof ViewContent.Text<ItemStack>(var component)) {
                        face = component;
                    } else {
                        continue;
                    }
                    var rows = fontMetrics().lines(face, r.width(), Math.max(1, r.height() / 9));
                    for (int row = 0; row < rows.size(); row++) {
                        var line = rows.get(row);
                        if (line != face && line.hoverEvent() == null) {
                            line = line.hoverEvent(HoverEvent.showText(face));
                        }
                        int width = measure(line);
                        int offset = switch (e.placement().alignment()) {
                            case START -> 0;
                            case CENTER -> (r.width() - width) / 2;
                            case END -> r.width() - width;
                        };
                        add(
                            lines,
                            r.y() + row * 9,
                            new Run(r.x() + Math.max(0, offset), width, line.colorIfAbsent(TextColor.color(0xffe9d4)))
                        );
                    }
                    continue;
                }
                case CanvasLayout.Action ignored -> throw new IllegalStateException("Unexpected action");
            }
            int alignedWidth = visualWidth < 0 ? advance : visualWidth;
            int offset = switch (e.placement().alignment()) {
                case END -> r.width() - alignedWidth;
                case CENTER -> (r.width() - alignedWidth) / 2;
                case START -> 0;
            };
            add(lines, r.y(), new Run(r.x() + Math.max(0, offset), advance, face));
        }
        var page = Component.text().shadowColor(ShadowColor.none());
        for (int y = 0; y < layout.height(); y += 9) {
            if (y != 0) {
                page.append(Component.newline());
            }
            int cursor = 0;
            for (var run : lines.getOrDefault(y, List.of())) {
                page.append(space.apply(run.x - cursor)).append(run.component);
                cursor = run.x + run.width;
            }
            page.append(space.apply(layout.width() - cursor));
        }
        return DialogBody.plainMessage(page.build(), Math.min(1024, layout.width() + 128));
    }

    static @Nullable MeasuredComponent fitIcon(IntFunction<MeasuredComponent> resolver, int width, int height, int suffix) {
        if (suffix > width) return null;
        var first = resolver.apply(height);
        if (fits(first, width, height, suffix)) return first;
        if (first.width() <= 0 || first.height() <= 0 || first.advance() < 0) return null;
        long extent = Math.max(first.width(), first.advance());
        long widthLimit = (long) first.height() * (width - suffix) / extent;
        long heightLimit = (long) height * height / first.height();
        int retryHeight = Math.clamp(Math.min(widthLimit, heightLimit), 1, height);
        if (retryHeight == height) return null;
        var retry = resolver.apply(retryHeight);
        return fits(retry, width, height, suffix) ? retry : null;
    }

    private static boolean fits(MeasuredComponent value, int width, int height, int suffix) {
        // Bitmap glyphs can leave one trailing spacing pixel outside their ink.
        return value.width() >= 0 && value.width() <= width && value.height() >= 0 && value.height() <= height
            && value.advance() >= 0 && (suffix == 0
                ? value.advance() <= (long) width + 1
                : (long) Math.max(value.width(), value.advance()) + suffix <= width);
    }

    private static void add(Map<Integer, List<Run>> rows, int y, Run run) {
        rows.computeIfAbsent(y, ignored -> new ArrayList<>()).add(run);
    }

    private Component tile(String name, int width) {
        var out = Component.text();
        for (int size = 128; size > 0; size /= 2) {
            while (width >= size) {
                out.append(sprite.apply(name + "_" + size)).append(space.apply(-1));
                width -= size;
            }
        }
        return out.build();
    }

    /**
     * Starts an RPG mapping with signed spacing, glyph lookup and Minecraft 26.4 font metrics.
     *
     * @param revision exact delivered pack revision
     * @param applied owner-thread check for this revision
     * @param font font containing the compiled glyphs
     * @param catalog bitmap font result
     * @return a new single-threaded builder
     * @since 1.0.0
     */
    public static Builder builder(String revision, Predicate<Player> applied, Key font, BitmapFont.Result catalog) {
        return new Builder(revision, applied, font, catalog);
    }

    /**
     * Configures a font-backed Canvas. Supplied resolvers are retained for the pack lifetime.
     *
     * @since 1.0.0
     */
    public static final class Builder {
        private final String revision;
        private final Predicate<Player> applied;
        private final Key font;
        private final Map<String, Component> symbols;
        private final Map<Component, BitmapFont.Glyph> metrics = new HashMap<>();
        private SpriteCatalog sprites;
        private String theme = "rpg";

        private Builder(String revision, Predicate<Player> applied, Key font, BitmapFont.Result catalog) {
            this.revision = revision;
            this.applied = applied;
            this.font = font;
            symbols = catalog.components(font);
            symbols.forEach((name, component) -> metrics.put(component, catalog.glyphs().get(name)));
            var widths = FontMetrics.vanilla26_4().withBitmap(font, catalog);
            sprites = new SpriteCatalog() {
                @Override
                public FontMetrics fontMetrics() {
                    return widths;
                }

                @Override
                public boolean contains(String name) {
                    return symbols.containsKey(name);
                }

                @Override
                public Component apply(String name) {
                    return Objects.requireNonNull(symbols.get(name), "Missing sprite: " + name);
                }
            };
        }

        /**
         * Overrides static sprite lookup, text metrics and optional dynamic rendering.
         *
         * @param sprites revision-scoped catalog including any required bitmap glyphs
         * @return this builder
         * @since 1.0.0
         */
        public Builder sprites(SpriteCatalog sprites) {
            this.sprites = Objects.requireNonNull(sprites);
            return this;
        }

        /**
         * Selects a theme instead of the default RPG theme.
         *
         * @param theme nonblank theme ID
         * @return this builder
         * @since 1.0.0
         */
        public Builder theme(String theme) {
            this.theme = Objects.requireNonNull(theme);
            return this;
        }

        /**
         * Builds the mapping. Item resolution runs on the player owner thread.
         *
         * @param icons measured resolver for owned stacks, queried at height eight for inline icons
         * @return a revision-scoped mapping
         * @throws IllegalArgumentException if the theme is blank
         * @since 1.0.0
         */
        public PaperCanvas build(SizedIcons icons) {
            var spaces = new ConcurrentHashMap<Integer, Component>();
            var catalog = sprites;
            return new PaperCanvas(
                revision,
                applied,
                catalog,
                pixels -> spaces.computeIfAbsent(pixels, n -> Component.text(BitmapFont.space(n)).font(font)),
                item -> icons.apply(item, 8),
                component -> {
                    var glyph = metrics.get(component);
                    return glyph == null ? (int) Math.ceil(catalog.fontMetrics().advance(component)) : glyph.advance();
                },
                icons,
                theme
            );
        }
    }
}
