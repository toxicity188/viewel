/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

import io.github.toxicity188.gaml.reflect.TypeToken;
import io.github.toxicity188.gaml.tree.YamlMapping;
import io.github.toxicity188.itemel.ItemTemplate;
import io.github.toxicity188.itemel.definition.ItemDefinition;
import io.github.toxicity188.itemel.paper.PaperItemel;
import io.github.toxicity188.lexel.ComponentTemplate;
import io.github.toxicity188.lexel.Lexel;
import io.github.toxicity188.lexel.config.ComponentDefinition;
import io.github.toxicity188.lexel.context.Context;
import io.github.toxicity188.viewel.ViewelBuilder;
import io.github.toxicity188.viewel.action.ActionContext;
import io.github.toxicity188.viewel.action.ViewAction;
import io.github.toxicity188.viewel.definition.ViewBundle;
import io.github.toxicity188.viewel.definition.ViewDefinition;
import io.github.toxicity188.viewel.definition.ViewelGaml;
import io.github.toxicity188.viewel.input.InputValues;
import io.github.toxicity188.viewel.paper.PaperViewel;
import io.github.toxicity188.viewel.provider.TextProvider;
import io.github.toxicity188.viewel.render.Renderer;
import io.github.toxicity188.viewel.session.ViewSession;
import io.github.toxicity188.viewel.view.ViewTemplate;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Exercises composition through the published API with a simulated host. */
final class InjectionConsumerTest {
    record Arguments<T>(T value) {}

    record Menu(
        List<ViewTemplate<Player, ItemStack>> pages,
        ComponentTemplate<Player> caption,
        ItemTemplate<Player, ItemStack> icon
    ) {}

    @Test
    void nestedVariantsUseHostSerializers() {
        var writes = new AtomicInteger();
        var gaml = ViewelGaml.builder()
            .registerSerializer(ViewDefinition.Text.class, (value, type, context) -> {
                writes.incrementAndGet();
                var payload = new YamlMapping();
                payload.put("text", context.serialize(value.text(), ViewDefinition.Provider.class));
                return payload;
            }).create();
        var view = gaml.fromYaml("title: Page\nbody: [{type: text, text: Hello}]", ViewDefinition.class);
        assertNotNull(view);
        var encoded = gaml.toYaml(view);
        assertEquals(1, writes.get());
        assertEquals("Hello", ((ViewDefinition.Text) gaml.fromYaml(encoded, ViewDefinition.class)
            .body().getFirst()).text().payload().asScalar().asString());
    }

    @Test
    void injectsHostObjectsAndCompilesNestedTemplatesOnce() {
        var bindings = new AtomicInteger();
        var calls = new AtomicInteger();
        var arguments = new TypeToken<Arguments<String>>() {};
        var itemBindings = new AtomicInteger();
        var gaml = ViewelGaml.builder()
            .registerDeserializer(ItemDefinition.class, (node, type, context) -> {
                itemBindings.incrementAndGet();
                return new ItemDefinition(node.asMapping());
            })
            .registerDeserializer(ComponentDefinition.class, (node, type, context) ->
                new ComponentDefinition("host-" + node.asScalar().asString()))
            .registerDeserializer(arguments, (node, type, context) -> {
                bindings.incrementAndGet();
                var fields = node.asMapping();
                assertEquals(1, fields.size());
                return new Arguments<>(fields.get("value").asScalar().asString());
            }).create();
        var lexel = Lexel.<Player>builder().create();
        var player = mock(Player.class);
        var plugin = mock(Plugin.class);
        var server = mock(Server.class);
        when(plugin.getServer()).thenReturn(server);
        when(plugin.getLogger()).thenReturn(Logger.getAnonymousLogger());
        var manager = mock(PluginManager.class);
        var stack = mock(ItemStack.class);
        when(stack.clone()).thenReturn(mock(ItemStack.class));
        var itemel = PaperItemel.builder(lexel).source("custom", (id, owner, context) -> stack).create();
        Renderer<Player, ItemStack> renderer = request -> Renderer.Handle.NONE;
        TextProvider<Player, ItemStack> external = (payload, context) -> {
            assertSame(gaml, context.gaml());
            assertSame(lexel, context.lexel());
            assertSame(itemel, context.itemel());
            return lexel.parse("external");
        };
        ViewAction<Player> callback = context -> calls.incrementAndGet();
        var bundle = gaml.fromYaml("""
            config-version: 1
            views:
              profile:
                title: {type: app:text, value: Profile}
                renderer: app:screen
                renderer-options: {value: screen}
                body:
                  - {type: text, text: {type: app:external}}
                  - {type: item, item: {type: app:item, value: icon}}
                buttons:
                  - {label: Save, action: {type: app:save, value: save}}
                  - {label: Call, action: {type: callback, id: app:call}}
            """, ViewBundle.class);
        assertNotNull(bundle);
        assertEquals(0, bindings.get());
        var builder = PaperViewel.builder(plugin, gaml, lexel, itemel);
        ViewelBuilder<Player, ItemStack> registrations = builder;
        registrations.textProviders(Map.of("app:external", external))
            .callbacks(Map.of("app:call", callback))
            .textProvider("app:text", arguments, options -> lexel.parse(options.value()))
            .itemProvider("app:item", arguments, options -> (owner, context) -> stack)
            .actionProvider("app:save", arguments, options -> context -> calls.addAndGet(options.value().length()))
            .renderer("app:screen", arguments, options -> renderer);
        assertThrows(IllegalArgumentException.class, () -> registrations.callbacks(Map.of("app:call", callback)));
        try (var bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(Bukkit::getPluginManager).thenReturn(manager);
            try (var engine = builder.create(bundle)) {
                assertSame(gaml, engine.gaml());
                assertSame(lexel, engine.lexel());
                assertSame(itemel, engine.itemel());
                assertEquals(4, bindings.get());
                var latest = engine.reference("profile");
                var original = latest.get();
                assertSame(renderer, original.renderer().orElseThrow());
                var menu = engine.templateGaml().fromYaml("""
                    pages:
                      - title: {type: app:text, value: Inline}
                      - title: Default
                    caption: Example
                    icon: {source: {type: custom, id: badge}}
                    """, Menu.class);
                assertNotNull(menu);
                assertNotNull(menu.icon());
                assertEquals(1, itemBindings.get());
                assertEquals(Component.text("host-Example"), menu.caption().build(player, Context.empty()));
                @SuppressWarnings("unchecked")
                ViewSession<Player> session = mock(ViewSession.class);
                var context = new ActionContext<>(player, session, Context.empty(), InputValues.EMPTY, new YamlMapping());
                for (int i = 0; i < 2; i++) {
                    var content = original.render(player, Context.empty());
                    assertEquals(Component.text("Profile"), content.title());
                    content.buttons().forEach(button -> button.action().execute(context));
                }
                assertEquals(5, bindings.get());
                assertEquals(10, calls.get());
                engine.reload(gaml.fromYaml("""
                    config-version: 1
                    views:
                      profile: {title: New}
                      inventory:
                        title: Items
                        body: [{type: item, item: {source: {type: custom, id: badge}}}]
                    """, ViewBundle.class));
                assertEquals(2, itemBindings.get());
                checkTitle(original, player, "Profile");
                checkTitle(latest.get(), player, "host-New");
                checkTitle(menu.pages().getFirst(), player, "Inline");
                checkTitle(menu.pages().getLast(), player, "host-Default");
            }
        }
    }

    private static void checkTitle(ViewTemplate<Player, ItemStack> template, Player player, String expected) {
        assertEquals(Component.text(expected), template.render(player, Context.empty()).title());
    }
}
