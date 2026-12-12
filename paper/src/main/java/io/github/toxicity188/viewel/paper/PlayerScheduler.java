/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.paper;

import com.tcoded.folialib.FoliaLib;
import com.tcoded.folialib.enums.EntityTaskResult;
import org.bukkit.entity.Player;
import org.bukkit.plugin.IllegalPluginAccessException;
import org.bukkit.plugin.Plugin;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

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

    Runnable repeat(Player player, Runnable action, Runnable retired) {
        var task = library.getScheduler().runAtEntityTimer(player, action, retired, 5, 5);
        if (task == null) throw new RejectedExecutionException("Player scheduler has retired");
        return task::cancel;
    }

    Executor executor(Player player) {
        return command -> {
            if (!library.getPlugin().isEnabled()) throw new RejectedExecutionException("Host plugin is disabled");
            if (owns(player)) {
                if (!player.isOnline()) throw new RejectedExecutionException("Player is offline");
                command.run();
                return;
            }
            next(player, command).exceptionally(error -> {
                library.getPlugin().getLogger().fine("Player executor retired: " + error);
                return null;
            });
        };
    }

    CompletableFuture<Void> next(Player player, Runnable action) {
        try {
            var scheduled = library.getScheduler().runAtEntity(player, ignored -> action.run());
            if (scheduled.getNow(null) == EntityTaskResult.SCHEDULER_RETIRED) {
                throw new RejectedExecutionException("Player scheduler has retired");
            }
            return scheduled.thenAccept(result -> {
                if (result != EntityTaskResult.SUCCESS) throw new RejectedExecutionException("Player retired: " + result);
            });
        } catch (IllegalPluginAccessException disabled) {
            throw new RejectedExecutionException("Host plugin cannot schedule player work", disabled);
        }
    }
}
