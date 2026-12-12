/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.paper;

import io.github.toxicity188.gaml.GamlBuilder;
import io.github.toxicity188.itemel.Itemel;
import io.github.toxicity188.lexel.Lexel;
import io.github.toxicity188.lexel.context.Context;
import io.github.toxicity188.viewel.animation.AnimationKey;
import io.github.toxicity188.viewel.animation.AnimationPlayback;
import io.github.toxicity188.viewel.definition.ViewBundle;
import io.github.toxicity188.viewel.definition.ViewelGaml;
import io.github.toxicity188.viewel.input.InputProvider;
import io.github.toxicity188.viewel.render.Renderer;
import io.github.toxicity188.viewel.state.ComputedState;
import io.github.toxicity188.viewel.state.StateKey;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class AnimationSessionTest {
    @Test
    @SuppressWarnings("unchecked")
    void clockKeepsDisplayedClickAndDraftValidAndCloseCancelsTheOnlyTask() {
        var tick = new AtomicReference<Runnable>();
        var cancelled = new AtomicBoolean();
        var shown = new AtomicReference<Renderer.Request<Player, ItemStack>>();
        var plugin = mock(Plugin.class);
        var player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        var lexel = Lexel.<Player>builder().create();
        Itemel<Player, ItemStack> itemel = mock(Itemel.class);
        when(itemel.lexel()).thenReturn(lexel);
        var manager = mock(PluginManager.class);
        try (var bukkit = mockStatic(Bukkit.class);
             var schedulers = mockConstruction(PlayerScheduler.class, (scheduler, _) -> {
                 when(scheduler.owns(player)).thenReturn(true);
                 when(scheduler.repeat(eq(player), any(), any())).thenAnswer(call -> {
                     assertTrue(tick.compareAndSet(null, call.getArgument(1)));
                     return (Runnable) () -> cancelled.set(true);
                 });
             })) {
            bukkit.when(Bukkit::getPluginManager).thenReturn(manager);
            var engine = PaperViewel.builder(plugin, lexel, itemel)
                .renderContext((_, c) -> c.toBuilder().put("host", 8.0).build())
                .computed(new ComputedState.Value<>(new StateKey<>("destination", Double.class), List.of("host"),
                    c -> Objects.requireNonNull(c.get("host", Double.class)) * 2))
                .computed(new ComputedState.Value<>(new StateKey<>("readout", Double.class), List.of("animation.fade.value"),
                    c -> c.get("animation.fade.value") instanceof Double value ? value : 0.0))
                .computed(new ComputedState.Value<>(new StateKey<>("display", Double.class), List.of("readout"),
                    c -> (Double) c.get("readout")))
                .easing("test:square", t -> t * t)
                .renderer("test:screen", _ -> request -> {
                shown.set(request);
                return Renderer.Handle.NONE;
            }).create();
            var gaml = ViewelGaml.registerDefinitions(new GamlBuilder()).create();
            var bundle = gaml.fromYaml("""
                config-version: 1
                views:
                  animated:
                    renderer: test:screen
                    title: Meter
                    body:
                      - {type: track, id: meter, kind: number, frames: [0, 1], ticks-per-frame: 10, repetitions: 1, loop: true, easing: linear}
                      - {type: tween, id: fade, from: 0, target: destination, duration: 10, auto-start: false, scope: session, easing: test:square}
                    inputs: [{type: text, id: draft, label: Draft}]
                    buttons:
                      - label: Pause
                        action: {type: animation, id: meter, operation: pause}
                  child:
                    renderer: test:screen
                    title: Child
                """, ViewBundle.class);
            assertNotNull(bundle);
            engine.reload(bundle);
            var cyclic = gaml.fromYaml(gaml.toYaml(bundle).replace("target: destination", "target: display"), ViewBundle.class);
            assertNotNull(cyclic);
            assertThrows(IllegalArgumentException.class, () -> engine.reload(cyclic));
            var session = engine.open(player, "animated", Context.empty());
            var fade = new AnimationKey<>("fade", Double.class);
            assertEquals(AnimationPlayback.State.PAUSED, session.animation(fade).orElseThrow().state());
            assertEquals(0.0, shown.get().displayed().get("readout"));
            session.animation(fade, AnimationPlayback.Operation.START, 0);
            var first = shown.get();
            tick.get().run();
            assertSame(first, shown.get());
            assertEquals(4.0, session.animation(fade).orElseThrow().value());
            session.animation(fade, AnimationPlayback.Operation.PAUSE, 0);
            assertEquals(0.5, session.animation("meter").orElseThrow().value());
            first.submit().accept(player, 0, Map.of("draft", "kept"), null);
            assertEquals("kept", session.inputs().get("draft"));
            assertEquals("PAUSED", shown.get().displayed().get("animation.meter.state"));
            assertEquals(4.0, shown.get().displayed().get("readout"));
            var renders = session.diagnostics().renders();
            tick.get().run();
            assertEquals(renders, session.diagnostics().renders());
            first.submit().accept(player, 0, Map.of("draft", "stale"), null);
            assertEquals("kept", session.inputs().get("draft"));
            session.animation("meter", AnimationPlayback.Operation.RESUME, 0);
            session.push("child");
            tick.get().run();
            session.back();
            assertEquals(5L, session.animation("meter").orElseThrow().elapsed());
            assertEquals("kept", shown.get().drafts().get("draft"));
            var beforeInput = session.diagnostics();
            var external = new CompletableFuture<InputProvider.Result<String>>();
            var received = new AtomicReference<InputProvider.Result<String>>();
            session.requestInput((_, _) -> external, new InputProvider.Request<>("field", String.class), received::set);
            tick.get().run();
            assertEquals(beforeInput.renders(), session.diagnostics().renders());
            external.complete(new InputProvider.Result.Success<>("submitted"));
            tick.get().run();
            assertEquals(new InputProvider.Result.Success<>("submitted"), received.get());
            assertEquals(5, session.animation("meter").orElseThrow().elapsed());
            assertEquals(beforeInput.sends(), session.diagnostics().sends());

            var replacement = gaml.fromYaml("config-version: 1\nviews: {other: {title: New}}", ViewBundle.class);
            assertNotNull(replacement);
            engine.reload(replacement);
            session.animation("meter", AnimationPlayback.Operation.SEEK, 12);
            session.animation("meter", AnimationPlayback.Operation.STOP, 0);
            long beforeStop = session.diagnostics().renders();
            tick.get().run();
            tick.get().run();
            assertEquals(beforeStop + 1, session.diagnostics().renders());
            assertEquals(AnimationPlayback.State.STOPPED, session.animation("meter").orElseThrow().state());
            var stopped = session.diagnostics();
            session.animation("meter", AnimationPlayback.Operation.STOP, 0);
            tick.get().run();
            assertEquals(stopped.renders(), session.diagnostics().renders());
            assertEquals(stopped.sends(), session.diagnostics().sends());
            session.close();
            assertTrue(cancelled.get());
            tick.get().run();
            assertTrue(engine.session(player).isEmpty());
            verify(schedulers.constructed().getFirst(), times(1)).repeat(eq(player), any(), any());
        }
    }
}
