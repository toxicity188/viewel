package io.github.toxicity188.viewel.paper;

import io.github.toxicity188.gaml.GamlBuilder;
import io.github.toxicity188.gaml.annotation.YamlNullable;
import io.github.toxicity188.viewel.action.ActionIntent;
import io.github.toxicity188.viewel.render.Presentation;
import io.github.toxicity188.viewel.render.Renderer;
import io.github.toxicity188.viewel.view.ViewContent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import net.wesjd.anvilgui.AnvilGUI;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.util.List;
import java.util.Map;
import java.util.Objects;

final class PaperAnvil implements Renderer<Player, ItemStack> {
    record Options(@YamlNullable String theme, @YamlNullable String background) {}

    private final Plugin plugin;
    private final PlayerScheduler scheduler;
    private final PaperCanvas pack;
    private final Component decoration;

    private PaperAnvil(Plugin plugin, PlayerScheduler scheduler, PaperCanvas pack, Component decoration) {
        this.plugin = plugin;
        this.scheduler = scheduler;
        this.pack = pack;
        this.decoration = decoration;
    }

    static PaperAnvil compile(Plugin plugin, PlayerScheduler scheduler, PaperCanvas pack, Presentation.Extension<Player> settings) {
        var options = settings.payload() == null ? new Options(null, null)
            : Objects.requireNonNull(new GamlBuilder().create().fromYamlTree(settings.payload(), Options.class));
        if ((options.theme() == null) != (options.background() == null)) {
            throw new IllegalArgumentException("Anvil theme and background must be supplied together");
        }
        var decoration = pack != null && pack.theme().equals(options.theme())
            ? pack.sprite().apply(options.background()) : Component.empty();
        return new PaperAnvil(plugin, scheduler, pack, decoration);
    }

    @Override
    public boolean available(Player player, ViewContent<Player, ItemStack> content) {
        return !scheduler.folia() && Bukkit.getMinecraftVersion().equals("26.4") && content.inputs().size() == 1
            && content.inputs().getFirst() instanceof ViewContent.TextInput && content.buttons().size() == 2
            && PaperViewel.buttonWithIntent(content, ActionIntent.SUBMIT) >= 0
            && PaperViewel.buttonWithIntent(content, ActionIntent.CANCEL) >= 0;
    }

    @Override
    public Handle present(Request<Player, ItemStack> request) {
        var edit = new Edit(request);
        try {
            edit.open();
            return edit;
        } catch (LinkageError | RuntimeException failure) {
            edit.dispose();
            plugin.getLogger().warning("Anvil adapter unavailable: " + failure);
            return PaperDialogRenderers.NATIVE.present(request);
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
            var form = request.content();
            var input = (ViewContent.TextInput) form.inputs().getFirst();
            var title = form.title();
            if (pack != null && request.pack().ready() && pack.revision().equals(request.pack().revision())) {
                title = Component.empty().append(decoration.color(net.kyori.adventure.text.format.NamedTextColor.WHITE)).append(Component.space()).append(title);
            }
            var draft = request.drafts().get(input.id());
            Bukkit.getPluginManager().registerEvents(this, plugin);
            gui = new AnvilGUI.Builder().plugin(plugin)
                .jsonTitle(GsonComponentSerializer.gson().serialize(title))
                .text(draft instanceof String value && input.accepts(value) ? value : input.initial())
                .onClick((slot, snapshot) -> {
                    if (disposed || submitting || slot != AnvilGUI.Slot.OUTPUT) return List.of();
                    var value = snapshot.getText();
                    if (!input.accepts(value) || value.isBlank() || value.chars().anyMatch(Character::isISOControl)) return List.of();
                    submitting = true;
                    schedule(ActionIntent.SUBMIT, Map.of(input.id(), value));
                    return List.of(AnvilGUI.ResponseAction.close());
                }).open(request.player());
        }

        @EventHandler
        public void closed(InventoryCloseEvent event) {
            if (disposed || gui == null || !event.getInventory().equals(gui.getInventory())) return;
            if (!submitting && event.getReason() == InventoryCloseEvent.Reason.PLAYER) {
                schedule(ActionIntent.CANCEL, Map.of());
            }
            HandlerList.unregisterAll(this);
        }

        private void schedule(ActionIntent intent, Map<String, ?> fields) {
            scheduler.next(request.player(), () -> {
                if (disposed || !request.player().isOnline()
                    || request.player().getOpenInventory().getTopInventory().getType() != org.bukkit.event.inventory.InventoryType.CRAFTING) return;
                request.submit().accept(request.player(), PaperViewel.buttonWithIntent(request.content(), intent), fields, null);
            });
        }

        @Override
        public boolean editing() { return !disposed; }

        @Override
        public void dispose() {
            if (disposed) return;
            disposed = true;
            HandlerList.unregisterAll(this);
            if (gui != null && request.player().getOpenInventory().getTopInventory().equals(gui.getInventory())) gui.closeInventory();
        }
    }
}
