package io.github.toxicity188.viewel.paper;

import io.github.toxicity188.gaml.GamlBuilder;
import io.github.toxicity188.itemel.Itemel;
import io.github.toxicity188.lexel.Lexel;
import io.github.toxicity188.lexel.context.Context;
import io.github.toxicity188.viewel.animation.AnimationPlayback;
import io.github.toxicity188.viewel.definition.ViewBundle;
import io.github.toxicity188.viewel.definition.ViewelGaml;
import io.github.toxicity188.viewel.input.InputProvider;
import io.github.toxicity188.viewel.render.Renderer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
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
            var engine = PaperViewel.builder(plugin, lexel, itemel).renderer("test:screen", _ -> request -> {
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
                    inputs: [{type: text, id: draft, label: Draft}]
                    buttons:
                      - label: Pause
                        action: {type: animation, id: meter, operation: pause}
                  child:
                    renderer: test:screen
                    title: Child
                """, ViewBundle.class);
            engine.reload(bundle);
            var session = engine.open(player, "animated", Context.empty());
            var first = shown.get();
            tick.get().run();
            assertSame(first, shown.get());
            assertEquals(0.5, session.animation("meter").orElseThrow().value());
            first.submit().accept(player, 0, Map.of("draft", "kept"), null);
            assertEquals("kept", session.inputs().get("draft"));
            assertEquals("PAUSED", shown.get().displayed().get("animation.meter.state"));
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

            engine.reload(gaml.fromYaml("config-version: 1\nviews: {other: {title: New}}", ViewBundle.class));
            session.animation("meter", AnimationPlayback.Operation.SEEK, 12);
            session.animation("meter", AnimationPlayback.Operation.STOP, 0);
            long beforeStop = session.diagnostics().renders();
            tick.get().run();
            tick.get().run();
            assertEquals(beforeStop + 1, session.diagnostics().renders());
            assertEquals(AnimationPlayback.State.STOPPED, session.animation("meter").orElseThrow().state());
            session.close();
            assertTrue(cancelled.get());
            tick.get().run();
            assertTrue(engine.session(player).isEmpty());
            verify(schedulers.constructed().getFirst(), times(1)).repeat(eq(player), any(), any());
        }
    }
}
