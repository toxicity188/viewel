package io.github.toxicity188.viewel.paper;

import com.tcoded.folialib.FoliaLib;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/**
 * Private adapter. Task cancellation is scoped to one returned handle.
 */
final class PlayerScheduler {
    private final FoliaLib library;

    PlayerScheduler(Plugin plugin) {
        library = new FoliaLib(plugin);
    }

    boolean owns(Player player) {
        return library.getScheduler().isOwnedByCurrentRegion(player);
    }

    boolean folia() {
        return library.isFolia();
    }

    Runnable repeat(Player player, Runnable action, Runnable retired) {
        var task = library.getScheduler().runAtEntityTimer(player, action, retired, 5, 5);
        return task == null ? () -> {
        } : task::cancel;
    }

    void next(Player player, Runnable action) {
        library.getScheduler().runAtEntity(player, ignored -> action.run());
    }
}
