/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.paper;

import io.github.toxicity188.itemel.Itemel;
import io.github.toxicity188.lexel.Lexel;
import io.github.toxicity188.viewel.definition.ViewBundle;
import io.github.toxicity188.viewel.definition.ViewelGaml;
import io.github.toxicity188.viewel.view.ViewBuilder;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BootstrapTest {
    @Test
    @SuppressWarnings("unchecked")
    void initialCompilationPrecedesRegistrationAndPartialStartupRollsBack() {
        var plugin = mock(Plugin.class);
        var manager = mock(PluginManager.class);
        var gaml = ViewelGaml.builder().create();
        var lexel = Lexel.<Player>builder().create();
        Itemel<Player, ItemStack> itemel = mock(Itemel.class);
        when(itemel.lexel()).thenReturn(lexel);
        var builder = PaperViewel.builder(plugin, gaml, lexel, itemel);
        var fixed = new ViewBuilder<Player, ItemStack>(lexel.parse("Fixed")).build();
        builder.views(Map.of("fixed", fixed));
        var bundle = gaml.fromYaml("""
            config-version: 1
            views:
              entry:
                title: Entry
                buttons: [{label: Next, action: {type: push, target: fixed}}]
            """, ViewBundle.class);
        var invalid = gaml.fromYaml("""
            config-version: 1
            views: {bad: {title: {type: app:missing}}}
            """, ViewBundle.class);
        var duplicate = gaml.fromYaml("config-version: 1\nviews: {fixed: {title: Duplicate}}", ViewBundle.class);
        assertNotNull(bundle);
        assertNotNull(invalid);
        assertNotNull(duplicate);
        try (var bukkit = mockStatic(Bukkit.class);
             var handlers = mockStatic(HandlerList.class);
             var schedulers = mockConstruction(PlayerScheduler.class)) {
            bukkit.when(Bukkit::getPluginManager).thenReturn(manager);
            assertThrows(IllegalArgumentException.class, () -> builder.create(invalid));
            assertThrows(IllegalArgumentException.class, () -> builder.create(duplicate));
            verifyNoInteractions(manager);
            schedulers.constructed().forEach(scheduler -> verifyNoInteractions(scheduler));

            var failure = new IllegalStateException("Registration failed");
            doNothing().doThrow(failure).doNothing().when(manager).registerEvents(any(), eq(plugin));
            assertSame(failure, assertThrows(IllegalStateException.class, () -> builder.create(bundle)));
            handlers.verify(() -> HandlerList.unregisterAll(any(PaperViewel.class)));
            handlers.verify(() -> HandlerList.unregisterAll(any(PaperContainer.Events.class)));

            try (var engine = builder.create(bundle)) {
                var reference = engine.reference("fixed");
                assertSame(fixed, reference.get());
                var before = engine.registry();
                assertThrows(IllegalArgumentException.class, () -> engine.reload(invalid));
                assertSame(before, engine.registry());
                assertSame(fixed, reference.get());
                engine.reload(Map.of());
                assertThrows(IllegalArgumentException.class, reference::get);
            }
            handlers.verify(() -> HandlerList.unregisterAll(any(Listener.class)), times(4));
        }
    }
}
