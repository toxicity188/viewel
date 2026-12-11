package io.github.toxicity188.viewel.paper;

import io.github.toxicity188.gaml.GamlBuilder;
import io.github.toxicity188.gaml.annotation.YamlNullable;
import io.github.toxicity188.viewel.render.Presentation;
import io.github.toxicity188.viewel.render.Renderer;
import io.github.toxicity188.viewel.view.ViewContent;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ItemLore;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;

record PaperContainer(
    PaperViewel engine,
    PlayerScheduler scheduler,
    PaperCanvas pack,
    Options options
) implements Renderer<Player, ItemStack> {
    record Slot(
        int slot,
        int body,
        @YamlNullable Integer button,
        @YamlNullable Integer lore
    ) {}

    record Options(
        int rows,
        List<Slot> slots,
        @YamlNullable String background
    ) {
        Options {
            if (rows < 1 || rows > 6) throw new IllegalArgumentException("Container rows must be 1 to 6");
            slots = List.copyOf(slots);
            var used = new HashSet<Integer>();
            for (var s : slots) {
                if (s.slot < 0 || s.slot >= rows * 9 || !used.add(s.slot) || s.body < 0
                    || s.button != null && s.button < 0 || s.lore != null && s.lore < 0) {
                    throw new IllegalArgumentException("Invalid container slot: " + s);
                }
            }
        }
    }

    static PaperContainer compile(PaperViewel engine, PlayerScheduler scheduler, PaperCanvas pack, Presentation.Extension<Player> settings) {
        var options = new GamlBuilder().create().fromYamlTree(Objects.requireNonNull(settings.payload()), Options.class);
        return new PaperContainer(engine, scheduler, pack, Objects.requireNonNull(options));
    }

    @Override
    public boolean available(Player player, ViewContent<Player, ItemStack> content) {
        return content.inputs().isEmpty();
    }

    @Override
    public Handle present(Request<Player, ItemStack> request) {
        var screen = new Screen(request);
        screen.update(request);
        request.player().openInventory(screen.inventory);
        if (!screen.owns()) throw new IllegalStateException("Container open was cancelled or replaced");
        return screen;
    }

    final class Screen implements InventoryHolder, Handle {
        private final Inventory inventory;
        private Request<Player, ItemStack> displayed;
        private boolean disposed;

        Screen(Request<Player, ItemStack> request) {
            var title = request.content().title();
            if (options.background != null && pack != null && request.pack().ready() && pack.revision().equals(request.pack().revision())) {
                var image = pack.sprite().apply(options.background);
                title = Component.empty().color(NamedTextColor.WHITE).append(pack.space().apply(-8)).append(image)
                    .append(pack.space().apply(8 - pack.iconAdvance().applyAsInt(image))).append(title);
            }
            inventory = Bukkit.createInventory(this, options.rows * 9, title);
        }

        void update(Request<Player, ItemStack> request) {
            var content = request.content();
            for (var slot : options.slots) {
                var item = switch (content.body().get(slot.body)) {
                    case ViewContent.Item<ItemStack> body -> body.value().clone();
                    case ViewContent.Text<ItemStack> text -> {
                        var paper = ItemStack.of(Material.PAPER);
                        paper.setData(DataComponentTypes.CUSTOM_NAME, text.component());
                        yield paper;
                    }
                };
                if (slot.button != null) item.setData(DataComponentTypes.CUSTOM_NAME, content.buttons().get(slot.button).label());
                if (slot.lore != null) {
                    var text = (ViewContent.Text<ItemStack>) content.body().get(slot.lore);
                    item.setData(DataComponentTypes.LORE, ItemLore.lore(List.of(text.component())));
                }
                if (!item.equals(inventory.getItem(slot.slot))) inventory.setItem(slot.slot, item);
            }
            displayed = request;
        }

        boolean owns() {
            return !disposed && displayed.player().getOpenInventory().getTopInventory().getHolder(false) == this;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }

        @Override
        public void dispose() {
            boolean close = owns();
            disposed = true;
            if (close) displayed.player().closeInventory();
        }

        private void click(int index) {
            var request = displayed;
            for (var slot : options.slots) {
                if (index != slot.slot || slot.button == null) continue;
                scheduler.next(request.player(), () -> {
                    if (owns() && displayed == request) request.submit().accept(request.player(), slot.button, Map.of(), null);
                });
                return;
            }
        }

        private PaperViewel owner() {
            return engine;
        }
    }

    record Events(PaperViewel engine) implements Listener {
        @EventHandler
        public void click(InventoryClickEvent event) {
            if (event.getView().getTopInventory().getHolder(false) instanceof Screen screen && screen.owner() == engine) {
                event.setCancelled(true);
                if (event.getWhoClicked() == screen.displayed.player() && screen.owns()
                    && (event.getClick() == ClickType.LEFT || event.getClick() == ClickType.RIGHT)) {
                    screen.click(event.getRawSlot());
                }
            }
        }

        @EventHandler
        public void drag(InventoryDragEvent event) {
            if (event.getView().getTopInventory().getHolder(false) instanceof Screen screen && screen.owner() == engine) {
                event.setCancelled(true);
            }
        }

        @EventHandler
        public void close(InventoryCloseEvent event) {
            if (event.getInventory().getHolder(false) instanceof Screen screen && screen.owner() == engine
                && event.getPlayer() == screen.displayed.player() && !screen.disposed) {
                screen.disposed = true;
                engine.session(screen.displayed.player()).filter(session -> session.id().equals(screen.displayed.sessionId()))
                    .ifPresent(session -> session.close());
            }
        }
    }
}
