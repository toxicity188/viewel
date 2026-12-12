/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.paper;

import io.github.toxicity188.gaml.Gaml;
import io.github.toxicity188.gaml.annotation.YamlNullable;
import io.github.toxicity188.viewel.action.ActionIntent;
import io.github.toxicity188.viewel.render.Presentation;
import io.github.toxicity188.viewel.render.Renderer;
import io.github.toxicity188.viewel.view.ViewContent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import net.wesjd.anvilgui.AnvilGUI;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;

final class PaperAnvil implements Renderer<Player, ItemStack> {
    /**
     * Selects the optional pack decoration for an Anvil presentation.
     * Supply both fields together to request a themed title.
     *
     * @param theme      matching Canvas pack theme, or null for an undecorated title
     * @param background sprite ID in the matching pack, or null when no theme is supplied
     * @since 1.0.0
     */
    record Options(
        @YamlNullable @Nullable String theme,
        @YamlNullable @Nullable String background
    ) {
    }

    private final Plugin plugin;
    private final PlayerScheduler scheduler;
    private final @Nullable PaperCanvas pack;
    private final Component decoration;
    private final PaperViewel engine;

    private PaperAnvil(
        Plugin plugin,
        PlayerScheduler scheduler,
        @Nullable PaperCanvas pack,
        Component decoration,
        PaperViewel engine
    ) {
        this.plugin = plugin;
        this.scheduler = scheduler;
        this.pack = pack;
        this.decoration = decoration;
        this.engine = engine;
    }

    static PaperAnvil compile(
        Gaml gaml,
        Plugin plugin,
        PlayerScheduler scheduler,
        @Nullable PaperCanvas pack,
        Presentation.Extension<Player> settings,
        PaperViewel engine
    ) {
        var payload = settings.payload();
        var options = payload == null ? new Options(null, null)
            : Objects.requireNonNull(gaml.fromYamlTree(payload, Options.class));
        if ((options.theme() == null) != (options.background() == null)) {
            throw new IllegalArgumentException("Anvil theme and background must be supplied together");
        }
        var decoration = pack != null && pack.theme().equals(options.theme())
            ? pack.sprite().apply(options.background()) : Component.empty();
        return new PaperAnvil(plugin, scheduler, pack, decoration, engine);
    }

    @Override
    public Handle present(Request<Player, ItemStack> request) {
        var content = request.content();
        if (content.inputs().size() != 1 || !(content.inputs().getFirst() instanceof ViewContent.TextInput)
            || content.buttons().size() != 2 || PaperViewel.buttonWithIntent(content, ActionIntent.SUBMIT) < 0
            || PaperViewel.buttonWithIntent(content, ActionIntent.CANCEL) < 0) {
            throw new IllegalArgumentException("Anvil requires a text input and one submit and cancel action");
        }
        var edit = new Edit(request);
        try {
            edit.open();
            return edit;
        } catch (LinkageError | RuntimeException failure) {
            edit.dispose();
            throw new IllegalStateException("Cannot open AnvilGUI on " + Bukkit.getMinecraftVersion(), failure);
        }
    }

    private final class Edit implements Handle, Listener {
        private final Request<Player, ItemStack> request;
        private AnvilGUI gui;
        private boolean disposed;
        private boolean submitting;

        Edit(Request<Player, ItemStack> request) {
            this.request = request;
        }

        void open() {
            if (!scheduler.owns(request.player())) throw new IllegalStateException("Expected player owner thread");
            var form = request.content();
            var input = (ViewContent.TextInput) form.inputs().getFirst();
            var title = form.title();
            if (pack != null && request.pack().ready() && pack.revision().equals(request.pack().revision())) {
                title = Component.empty().append(decoration.color(NamedTextColor.WHITE)).append(Component.space()).append(title);
            }
            var draft = request.drafts().get(input.id());
            Bukkit.getPluginManager().registerEvents(this, plugin);
            gui = new AnvilGUI.Builder().plugin(plugin)
                .mainThreadExecutor(scheduler.executor(request.player()))
                .jsonTitle(GsonComponentSerializer.gson().serialize(title))
                .text(draft instanceof String value && input.accepts(value) ? value : input.initial())
                .onClickAsync((slot, snapshot) -> {
                    if (submitting || slot != AnvilGUI.Slot.OUTPUT || !ownsInventory()) return CompletableFuture.completedFuture(List.of());
                    var value = snapshot.getText();
                    if (!input.accepts(value) || value.isBlank() || value.chars().anyMatch(Character::isISOControl)) {
                        return CompletableFuture.completedFuture(List.of());
                    }
                    // Finish the inventory click transaction before closing the owned menu.
                    return scheduler.next(request.player(), () -> {
                    }).thenApply(ignored -> List.of((anvil, _) -> {
                        if (!ownsInventory() || engine.isStale(request)) return;
                        submitting = true;
                        anvil.closeInventory();
                        schedule(ActionIntent.SUBMIT, Map.of(input.id(), value));
                    }));
                }).open(request.player());
        }

        @EventHandler
        public void closed(InventoryCloseEvent event) {
            if (event.getPlayer() != request.player() || disposed || gui == null || !event.getInventory().equals(gui.getInventory())) return;
            HandlerList.unregisterAll(this);
            if (submitting) return;
            if (event.getReason() == InventoryCloseEvent.Reason.PLAYER) {
                schedule(ActionIntent.CANCEL, Map.of());
            } else {
                disposed = true;
                engine.screenClosed(request, event.getReason());
            }
        }

        private void schedule(ActionIntent intent, Map<String, ?> fields) {
            scheduler.next(request.player(), () -> {
                if (disposed || !request.player().isOnline() || engine.isStale(request)) return;
                if (request.player().getOpenInventory().getTopInventory().getType() != InventoryType.CRAFTING) {
                    engine.screenClosed(request, InventoryCloseEvent.Reason.OPEN_NEW);
                    return;
                }
                request.submit().accept(request.player(), PaperViewel.buttonWithIntent(request.content(), intent), fields, null);
            });
        }

        private boolean ownsInventory() {
            return scheduler.owns(request.player()) && !disposed && gui != null
                && request.player().getOpenInventory().getTopInventory().equals(gui.getInventory());
        }

        @Override
        public boolean editing() {
            return !disposed;
        }

        @Override
        public void dispose() {
            if (disposed) return;
            boolean close = ownsInventory();
            disposed = true;
            HandlerList.unregisterAll(this);
            if (close) {
                gui.closeInventory();
            }
        }
    }
}
