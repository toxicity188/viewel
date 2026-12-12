/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.paper;

import io.github.toxicity188.itemel.Itemel;
import io.github.toxicity188.lexel.Lexel;
import io.github.toxicity188.lexel.context.Context;
import io.github.toxicity188.viewel.definition.ViewBundle;
import io.github.toxicity188.viewel.definition.ViewelGaml;
import io.github.toxicity188.viewel.input.InputProvider;
import io.github.toxicity188.viewel.render.Renderer;
import io.github.toxicity188.viewel.session.CloseContext;
import io.github.toxicity188.viewel.session.RefreshPolicy;
import io.github.toxicity188.viewel.session.RefreshSafety;
import io.github.toxicity188.viewel.session.ViewLifecycle.Reason;
import io.github.toxicity188.viewel.state.StateKey;
import io.github.toxicity188.viewel.view.ViewTemplate;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SessionTerminationTest {
    private final Player player = mock(Player.class);
    private final Renderer.OwnedHandle owned = mock(Renderer.OwnedHandle.class);
    private final PaperDialogRenderers.Canvas canvas = mock(PaperDialogRenderers.Canvas.class);
    private final List<Renderer.Request<Player, ItemStack>> sends = new ArrayList<>();
    private final List<CloseContext> closed = new ArrayList<>();
    private final MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class);
    private final MockedStatic<HandlerList> handlers = mockStatic(HandlerList.class);
    private MockedConstruction<PlayerScheduler> schedulers;
    private PaperViewel engine;
    private Runnable tick;
    private Runnable retire;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void start() {
        var plugin = mock(Plugin.class);
        when(plugin.getLogger()).thenReturn(Logger.getAnonymousLogger());
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        var manager = mock(PluginManager.class);
        bukkit.when(Bukkit::getPluginManager).thenReturn(manager);
        schedulers = mockConstruction(PlayerScheduler.class, (scheduler, _) -> {
            when(scheduler.owns(player)).thenReturn(true);
            when(scheduler.repeat(eq(player), any(), any())).thenAnswer(call -> {
                tick = call.getArgument(1);
                retire = call.getArgument(2);
                return (Runnable) () -> {};
            });
        });
        when(owned.owns()).thenReturn(true);
        when(canvas.available(eq(player), any())).thenReturn(true);
        when(canvas.present(any())).thenAnswer(call -> {
            sends.add(call.getArgument(0));
            return Renderer.Handle.NONE;
        });
        var lexel = Lexel.<Player>builder().create();
        Itemel<Player, ItemStack> itemel = mock(Itemel.class);
        when(itemel.lexel()).thenReturn(lexel);
        var gaml = ViewelGaml.builder().create();
        var bundle = Objects.requireNonNull(gaml.fromYaml("""
            config-version: 1
            views:
              animated:
                title: Forge
                refresh: {policy: on-change, safety: allow-reopen, min-interval-ticks: 10}
                body: [{type: tween, id: forge, from: 0, to: 1, duration: 60, easing: linear}]
                buttons: [{preset: close}]
              draft:
                title: Draft
                refresh: {policy: on-change, safety: allow-reopen}
                inputs: [{type: text, id: name, label: Name}]
              child:
                title: Child
                renderer: test:owned
                refresh: {policy: on-change}
            """, ViewBundle.class));
        engine = PaperViewel.builder(plugin, gaml, lexel, itemel)
            .renderer("test:owned", _ -> request -> {
                sends.add(request);
                return owned;
            })
            .create(Objects.requireNonNull(gaml.fromYaml(gaml.toYaml(bundle), ViewBundle.class)));
    }

    @AfterEach
    void stop() {
        if (engine != null) engine.close();
        schedulers.close();
        handlers.close();
        bukkit.close();
    }

    @Test
    void sendsChangedSamplesThroughCompletionAndDisarmsOnlyAfterSuccessfulSend() {
        var view = engine.registry().get("animated");
        assertEquals(RefreshSafety.ALLOW_REOPEN, view.refreshPolicy().safety());
        var session = engine.open(player, view.withPresentation(view.presentation(), canvas));
        session.onClose(closed::add, shown -> "COMPLETED".equals(shown.get("animation.forge.state")));
        tick.run();
        assertEquals(1, sends.size());
        for (int i = 1; i < 6; i++) tick.run();
        assertEquals(0.5, sends.getLast().displayed().get("animation.forge.value"));
        sends.getFirst().submit().accept(player, 0, Map.of(), null);
        assertTrue(session.isActive());
        for (int i = 0; i < 8; i++) tick.run();
        assertEquals(7, sends.size());
        assertEquals(1.0, sends.getLast().displayed().get("animation.forge.value"));
        assertEquals("COMPLETED", sends.getLast().displayed().get("animation.forge.state"));
        session.close();
        assertTrue(closed.isEmpty());
    }

    @Test
    void replacingAnInlineViewRejectsTheOldRequestEvenAtTheSameRevision() {
        record Menu(ViewTemplate<Player, ItemStack> page) {}
        var menu = engine.templateGaml().fromYaml("page: {title: Inline, renderer: 'test:owned'}", Menu.class);
        assertNotNull(menu);
        engine.open(player, menu.page());
        var request = sends.getFirst();
        assertFalse(engine.isStale(request));
        engine.open(player, menu.page());
        assertEquals(request.revision(), sends.getLast().revision());
        assertTrue(engine.isStale(request));
    }

    @Test
    void retirementDuringGuardDoesNotConsumeAnotherRevision() {
        var view = engine.registry().get("animated");
        var session = engine.open(player, view.withPresentation(view.presentation(), canvas));
        var request = sends.getFirst();
        request.submit().accept(player, 0, Map.of(), _ -> {
            retire.run();
            return true;
        });
        assertFalse(session.isActive());
        assertEquals(request.revision() + 1, session.revision());
        verify(player, never()).closeDialog();
    }

    @Test
    void nullProviderResultResumesWithFailure() {
        var session = engine.open(player, "child");
        var results = new ArrayList<InputProvider.Result<String>>();
        session.requestInput(
            (_, _) -> CompletableFuture.completedFuture(null),
            new InputProvider.Request<>("name", String.class),
            results::add
        );
        tick.run();
        assertFalse(session.isSuspended());
        assertInstanceOf(InputProvider.Result.Failure.class, results.getFirst());
    }

    @Test
    void failedLastSendKeepsFallback() {
        var view = engine.registry().get("animated");
        var session = engine.open(player, view.withPresentation(view.presentation(), canvas));
        session.onClose(closed::add, shown -> "COMPLETED".equals(shown.get("animation.forge.state")));
        for (int i = 0; i < 11; i++) tick.run();
        doThrow(new IllegalStateException("send failed")).when(canvas).present(any());
        tick.run();
        assertFalse(session.isActive());
        assertEquals(Reason.SEND_FAILURE, closed.getFirst().reason());
    }

    @Test
    void preservesDraftExternalInputAndDefaultPolicy() {
        var legacy = new RefreshPolicy(RefreshPolicy.Mode.ON_CHANGE, Set.of(), 5);
        assertEquals(legacy, engine.registry().get("child").refreshPolicy());
        assertEquals(RefreshSafety.OWNED_ONLY, legacy.safety());
        var animated = engine.registry().get("animated");
        var view = animated.withPresentation(animated.presentation(), canvas);
        engine.open(player, view.withRefreshPolicy(legacy));
        tick.run();
        var draft = engine.registry().get("draft");
        var editing = engine.open(player, draft.withPresentation(draft.presentation(), canvas));
        editing.state().set(StateKey.integer("changed"), 1);
        tick.run();
        var session = engine.open(player, view);
        session.requestInput((_, _) -> new CompletableFuture<>(), new InputProvider.Request<>("name", String.class), _ -> fail());
        tick.run();
        tick.run();
        assertEquals(3, sends.size());
    }

    @ParameterizedTest
    @EnumSource(value = Reason.class, names = {
        "QUIT", "DEATH", "EXPLICIT", "REPLACE", "TIMEOUT", "ENGINE_CLOSE", "SCREEN_LOST", "SCHEDULER_RETIRED"
    })
    void retiresOnceWithCommittedState(Reason reason) {
        var session = engine.open(player, "child", Context.empty());
        var removed = session.onClose(_ -> fail());
        removed.close();
        removed.close();
        session.onClose(_ -> {
            throw new IllegalArgumentException("isolated failure");
        });
        session.onClose(context -> {
            assertFalse(session.isActive());
            session.close();
            assertThrows(IllegalStateException.class, () -> engine.open(player, "child"));
            closed.add(context);
        });
        session.push("child");
        session.replace("child", Context.empty());
        session.back();
        assertTrue(closed.isEmpty());
        var key = StateKey.integer("balance");
        session.state().batch(state -> state.set(key, 6));
        session.locals().set(key, 99);
        tick.run();
        var future = new CompletableFuture<Integer>();
        var results = new ArrayList<>();
        session.load(future, results::add);
        var oldTick = tick;
        var oldRetire = retire;
        long revision = session.revision();
        switch (reason) {
            case QUIT -> {
                var quit = mock(PlayerQuitEvent.class);
                when(quit.getPlayer()).thenReturn(player);
                engine.onQuit(quit);
            }
            case DEATH -> {
                var death = mock(PlayerDeathEvent.class);
                when(death.getEntity()).thenReturn(player);
                engine.onDeath(death);
            }
            case EXPLICIT -> session.close();
            case REPLACE -> engine.open(player, "child");
            case TIMEOUT -> {
                for (int i = 0; i < 1199; i++) tick.run();
            }
            case ENGINE_CLOSE -> engine.close();
            case SCREEN_LOST -> {
                when(owned.owns()).thenReturn(false);
                tick.run();
            }
            case SCHEDULER_RETIRED -> CompletableFuture.runAsync(retire).join();
            default -> fail();
        }
        future.complete(42);
        oldRetire.run();
        oldTick.run();
        session.close();
        assertEquals(1, results.size());
        assertEquals(revision + 1, session.revision());
        assertEquals(1, closed.size());
        assertEquals(session.id(), closed.getFirst().sessionId());
        assertEquals(reason, closed.getFirst().reason());
        assertEquals(6, closed.getFirst().state().get("balance"));
        assertEquals(reason == Reason.REPLACE, engine.session(player).isPresent());
    }

    @ParameterizedTest
    @EnumSource(value = InventoryCloseEvent.Reason.class, names = {"PLAYER", "OPEN_NEW"})
    void onlyTheCurrentInventoryCanEndTheSession(InventoryCloseEvent.Reason reason) {
        var session = engine.open(player, "child");
        session.onClose(closed::add);
        session.state().set(StateKey.integer("changed"), 1);
        tick.run();
        engine.screenClosed(sends.getFirst(), reason);
        assertTrue(session.isActive());
        engine.screenClosed(sends.getLast(), reason);
        assertEquals(1, closed.size());
        assertEquals(reason == InventoryCloseEvent.Reason.PLAYER ? Reason.SCREEN_CLOSED : Reason.SCREEN_REPLACED,
            closed.getFirst().reason());
    }

    @Test
    void disabledPluginCanRetireWithoutOwnerOrInventoryAccess() {
        var session = engine.open(player, "child");
        session.onClose(closed::add);
        when(schedulers.constructed().getFirst().owns(player)).thenReturn(false);
        engine.close();
        retire.run();
        verify(owned, never()).dispose();
        assertEquals(1, closed.size());
        assertEquals(Reason.ENGINE_CLOSE, closed.getFirst().reason());
    }
}
