/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.demo;

import io.github.toxicity188.itemel.paper.PaperItemel;
import io.github.toxicity188.lexel.Lexel;
import io.github.toxicity188.lexel.context.Context;
import io.github.toxicity188.viewel.action.ActionContext;
import io.github.toxicity188.viewel.action.ViewAction;
import io.github.toxicity188.viewel.animation.AnimationKey;
import io.github.toxicity188.viewel.animation.AnimationPlayback;
import io.github.toxicity188.viewel.definition.ViewBundle;
import io.github.toxicity188.viewel.definition.ViewelGaml;
import io.github.toxicity188.viewel.pack.AssetCatalog;
import io.github.toxicity188.viewel.paper.PaperViewel;
import io.github.toxicity188.viewel.session.ViewSession;
import io.github.toxicity188.viewel.state.ComputedState;
import io.github.toxicity188.viewel.state.LoadResult;
import io.github.toxicity188.viewel.state.StateKey;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import io.papermc.paper.event.entity.EntityEquipmentChangedEvent;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Permission-gated native Dialog reference consumer.
 *
 * @since 1.0.0
 */
public final class ViewelTest extends JavaPlugin implements Listener {
    /**
     * Creates the reference plugin for the Paper plugin loader.
     *
     * @since 1.0.0
     */
    public ViewelTest() {
    }

    private static final StateKey<Integer> MAP_STEP = StateKey.integer("mapStep");
    private static final StateKey<String> NAME = StateKey.string("nickname");
    private static final StateKey<Integer> CHANGES = StateKey.integer("changes");
    private static final StateKey<Double> XP = StateKey.decimal("xp");
    private static final StateKey<String> STATUS = StateKey.string("status");
    private static final StateKey<Enhancement> GEAR = StateKey.of("demoGear", Enhancement.class);
    private static final AnimationKey<Double> FORGE = AnimationKey.decimal("forge");
    private PaperViewel engine;
    private volatile JournalPack pack;
    private ViewBundle definitions;
    private final Set<UUID> pendingEquipment = java.util.concurrent.ConcurrentHashMap.newKeySet();

    @Override
    public void onEnable() {
        try {
            initialize();
        } catch (RuntimeException failure) {
            releaseResources();
            throw failure;
        }
    }

    private record AttributeOptions(String key) {}

    private record EquipmentOptions(EquipmentSlot slot) {}

    private void initialize() {
        saveDefaultConfig();
        var gaml = AssetCatalog.register(ViewelGaml.builder()).create();
        try (var reader = new InputStreamReader(Objects.requireNonNull(getResource("profile.yml")), StandardCharsets.UTF_8)) {
            definitions = Objects.requireNonNull(gaml.fromYaml(reader, ViewBundle.class));
        } catch (java.io.IOException e) {
            throw new IllegalStateException("Cannot load profile.yml", e);
        }
        try {
            pack = new JournalPack(this, gaml);
        } catch (java.io.IOException error) {
            throw new IllegalStateException(error);
        }
        var lexel = Lexel.<Player>builder().localeProvider(Player::locale).create();
        var itemel = PaperItemel.builder(lexel).create();
        var emptySlot = itemel.itemBuilder().material("minecraft:gray_stained_glass_pane").name("<gray>Empty slot").lore("<dark_gray>Equipment").build();
        var builder = PaperViewel.builder(this, gaml, lexel, itemel).canvas(pack.style());
        builder.renderContext(ViewelTest::journalContext)
            .computed(ComputedState.of(
                StateKey.flag("hasPrevious"),
                c -> Objects.requireNonNullElse(c.get("page", Integer.class), 0) > 0,
                "page"
            ))
            .computed(ComputedState.of(
                StateKey.flag("hasNext"),
                c -> c.get("names") instanceof List<?> names && (long) (Objects.requireNonNullElse(c.get("page", Integer.class), 0) + 1) * 5 < names.size(),
                "names",
                "page"
            ))
            .textProvider("demo:map-position", _ -> (p, c) -> Component.text(
                local(p, "Marker ", "표식 ") + Objects.requireNonNullElse(c.get(MAP_STEP.name(), Integer.class), 0)))
            .callback("demo:move-marker", allowed(a -> {
                var locals = a.session().locals();
                locals.set(MAP_STEP, (locals.get(MAP_STEP).orElse(0) + 3) % 300);
                a.session().refresh();
            }))
            .textProvider("demo:name", _ -> (p, c) -> {
                var alias = Objects.requireNonNullElse(c.get("nickname", String.class), p.getName());
                return Component.text(alias.equals(p.getName()) ? alias : alias + " · " + p.getName());
            })
            .computed(ComputedState.of(
                StateKey.string("changesLabel"),
                c -> String.valueOf(Objects.requireNonNullElse(c.get("changes", Integer.class), 0)),
                "changes"
            ))
            .textProvider("demo:vitals", _ -> (p, _) -> Component.text(String.format(Locale.ROOT,
                local(p, "Health %.1f / %.1f   •   Level %d   •   XP %.0f%%", "체력 %.1f / %.1f   •   레벨 %d   •   경험치 %.0f%%"),
                p.getHealth(), attribute(p, Attribute.MAX_HEALTH), p.getLevel(), 100.0 * p.getExp())))
            .textProvider("demo:attribute", AttributeOptions.class, options -> {
                var stat = Stat.valueOf(options.key().toUpperCase(Locale.ROOT));
                return (p, c) -> Component.text(local(p, stat.english, stat.korean) + "   " +
                    String.format(Locale.ROOT, "%.3f", c.get(stat.key().name(), Double.class)));
            })
            .textProvider("demo:progress", _ -> (p, c) -> {
                var progress = Objects.requireNonNullElse(c.get("animation.showcase.progress", Double.class), c.get(XP.name(), Double.class));
                return Component.text(local(p, "Progress", "진행률") + "   " + Math.round(progress * 100) + "%");
            })
            .textProvider("demo:frame", _ -> (p, c) -> Component.text(local(p, "Frame ", "프레임 ") +
                c.get("frameNumber") + " / 8 · " + c.get("animation.showcase.position") + " ticks"))
            .textProvider("demo:forge-status", _ -> (p, c) -> {
                var status = Boolean.TRUE.equals(c.get("forging")) ? local(p, "Forging", "강화 중") : switch (gear(c).outcome()) {
                    case READY -> local(p, "Ready", "준비 완료");
                    case SUCCESS -> local(p, "Success", "강화 성공");
                    case FAILURE -> local(p, "Failure", "강화 실패");
                };
                return Component.text(status + "   " + c.get("forgePercent"));
            })
            .textProvider("demo:status", _ -> (p, c) -> Component.text(switch (Objects.requireNonNullElse(c.get("status", String.class), "idle")) {
                case "loading" -> local(p, "Loading…", "불러오는 중…");
                case "ready" -> local(p, "Ready", "준비 완료");
                case "error" -> local(p, "Error — retry available", "오류 — 재시도 가능");
                default -> local(p, "Idle", "대기");
            }))
            .itemProvider("demo:head", _ -> (p, _) -> {
                var head = ItemStack.of(Material.PLAYER_HEAD);
                head.setData(DataComponentTypes.PROFILE, ResolvableProfile.resolvableProfile(p.getPlayerProfile()));
                return head;
            })
            .itemProvider("demo:equipment", EquipmentOptions.class, options -> (p, c) -> {
                var item = p.getInventory().getItem(options.slot());
                if (!item.isEmpty()) return item;
                var empty = emptySlot.build(p, c);
                empty.editMeta(meta -> meta.displayName(Component.text(local(p, "Empty slot", "빈 슬롯"))));
                return empty;
            })
            .computed(ComputedState.of(
                StateKey.flag("forging"),
                c -> "PLAYING".equals(c.get("animation.forge.state")),
                "animation.forge.state"
            ))
            .computed(ComputedState.of(
                StateKey.decimal("forgeProgress"),
                c -> Boolean.TRUE.equals(c.get("forging"))
                    ? Objects.requireNonNull(c.get(FORGE.valueKey().name(), Double.class))
                    : gear(c).outcome() == Enhancement.Outcome.READY ? 0.0 : 1.0,
                "forging",
                FORGE.valueKey().name(),
                GEAR.name()
            ))
            .computed(ComputedState.of(
                StateKey.string("forgePercent"),
                c -> Math.round(100 * Objects.requireNonNull(c.get("forgeProgress", Double.class))) + "%",
                "forgeProgress"
            ))
            .computed(ComputedState.of(
                StateKey.integer("shownLevel"),
                c -> gear(c).level() - (Boolean.TRUE.equals(c.get("forging")) && gear(c).outcome() == Enhancement.Outcome.SUCCESS ? 1 : 0),
                GEAR.name(),
                "forging"
            ))
            .computed(ComputedState.of(
                StateKey.string("forgeAction"),
                c -> Objects.requireNonNull(c.get(Boolean.TRUE.equals(c.get("forging")) ? "forgingLabel" : "attemptLabel", String.class)),
                "forging",
                "forgingLabel",
                "attemptLabel"
            ))
            .computed(ComputedState.of(
                StateKey.flag("canAttempt"),
                c -> !Boolean.TRUE.equals(c.get("forging")) && gear(c).materials() >= Enhancement.COST,
                "forging",
                GEAR.name()
            ))
            .callback("demo:enhance", allowed(this::enhance))
            .callback("demo:equip", allowed(this::toggleGear))
            .callback("demo:save", allowed(a -> {
                var name = a.inputs().get("nickname", String.class).orElseThrow().strip();
                if (name.isEmpty()) {
                    a.player().sendMessage(local(a.player(), "Enter a name.", "이름을 입력하세요."));
                    a.session().refresh();
                    return;
                }
                a.session().state().set(NAME, name);
                a.session().back();
            }))
            .callback("demo:load", allowed(a -> load(a.session(), false)))
            .callback("demo:fail", allowed(a -> load(a.session(), true)));
        builder.computed(ComputedState.of(
            StateKey.integer("frameNumber"),
            c -> 1 + Objects.requireNonNullElse(c.get("animation.showcase.frame", Integer.class), 0),
            "animation.showcase.frame"
        ));
        builder.computed(ComputedState.of(
            StateKey.flag("livePlayback"),
            c -> !Boolean.TRUE.equals(c.get("fixture")) && "PLAYING".equals(c.get("animation.showcase.state")),
            "animation.showcase.state",
            "fixture"
        ));
        builder.computed(ComputedState.of(
            StateKey.flag("sampledPlayback"),
            c -> !Boolean.TRUE.equals(c.get("livePlayback")),
            "livePlayback"
        ));
        builder.computed(ComputedState.of(
            StateKey.string("playback"),
            c -> c.get(switch (Objects.requireNonNullElse(c.get("animation.showcase.state", String.class), "PLAYING")) {
                case "STOPPED", "COMPLETED" -> "stoppedLabel";
                case "PAUSED" -> "pausedLabel";
                default -> "playingLabel";
            }, String.class),
            "animation.showcase.state"
        ));
        for (int i = 0; i < 8; i++) {
            int number = i + 1;
            builder.computed(ComputedState.of(
                StateKey.flag("frame" + i),
                c -> Boolean.TRUE.equals(c.get("sampledPlayback")) && Integer.valueOf(number).equals(c.get("frameNumber")),
                "frameNumber",
                "sampledPlayback"
            ));
        }
        for (var outcome : Enhancement.Outcome.values()) {
            builder.computed(ComputedState.of(
                StateKey.flag("forge" + outcome.name()),
                c -> !Boolean.TRUE.equals(c.get("forging")) && gear(c).outcome() == outcome,
                "forging",
                GEAR.name()
            ));
        }
        engine = builder.create(definitions);
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getPluginManager().registerEvents(new ContainerProbe(engine), this);
        registerCommand("vieweltest", (source, args) -> {
            if (!(source.getSender() instanceof Player p) || !p.hasPermission("vieweltest.use")) return;
            if (args.length == 1 && args[0].equals("container-probe")) {
                ContainerProbe.open(engine, p, profileContext(p, false));
                return;
            }
            if (args.length == 1 && args[0].equals("sample-frame")) {
                engine.session(p).filter(s -> s.state().get(StateKey.flag("fixture")).orElse(false)).ifPresent(s -> {
                    if (s.animation("showcase").isEmpty()) return;
                    s.animation("showcase", AnimationPlayback.Operation.SEEK, 100);
                    s.refresh();
                });
                return;
            }
            if (args.length == 1 && args[0].equals("pack")) {
                pack.offer(p);
                return;
            }
            if (args.length == 1 && args[0].equals("pack-fail")) {
                pack.offerMissing(p);
                return;
            }
            if (args.length == 1 && args[0].equals("pack-reload")) {
                JournalPack candidate = null;
                try {
                    reloadConfig();
                    candidate = new JournalPack(this, gaml);
                    synchronized (this) {
                        engine.reload(definitions, candidate.style());
                        var old = pack;
                        pack = candidate;
                        old.close();
                        candidate.offer(p);
                    }
                } catch (RuntimeException | java.io.IOException error) {
                    if (candidate != null && candidate != pack) {
                        candidate.close();
                    }
                    getLogger().warning("Pack reload failed: " + error.getClass().getSimpleName());
                }
                return;
            }
            if (args.length == 1 && args[0].equals("end")) {
                engine.session(p).ifPresent(ViewSession::close);
                return;
            }
            if (args.length == 1 && args[0].equals("foreign")) {
                p.openInventory(getServer().createInventory(null, 9, Component.text("Foreign inventory")));
                return;
            }
            if (args.length == 1 && args[0].equals("probe")) {
                pack.probe(p);
                return;
            }
            if (args.length == 1 && args[0].equals("refresh")) {
                engine.session(p).ifPresent(ViewSession::refresh);
                return;
            }
            if (args.length == 1 && args[0].equals("invalidate")) {
                for (int i = 0; i < 3; i++) {
                    engine.invalidate(p, "equipment");
                }
                return;
            }
            if (args.length == 1 && args[0].equals("burst")) {
                engine.session(p).ifPresent(s -> {
                    var key = StateKey.integer("refreshProbe");
                    for (int i = 0; i < 8; i++) {
                        s.locals().set(key, s.locals().get(key).orElse(0) + 1);
                        s.refresh();
                    }
                });
                return;
            }
            if (args.length == 1 && args[0].equals("debug")) {
                engine.session(p).ifPresent(s -> {
                    p.sendMessage(s.id() + " " + s.diagnostics() + " " + s.locals().snapshot().values());
                    p.sendMessage("Forge " + s.state().get(GEAR).orElseThrow() + " " + s.animation(FORGE).map(sample -> sample.state().name()).orElse("absent"));
                    for (var stat : Stat.values()) {
                        p.sendMessage(stat.name() + " state=" + s.state().get(stat.key()).orElseThrow()
                            + " live=" + attribute(p, stat.attribute));
                    }
                });
                return;
            }
            var route = args.length == 1 ? args[0] : "";
            boolean fixture = route.equals("fixture") || route.equals("playback-fixture");
            var root = switch (route) {
                case "container", "raster" -> route;
                default -> "profile";
            };
            var journal = pack;
            var previous = engine.session(p);
            Runnable open = () -> {
                if (pack == journal && engine.session(p).equals(previous)) {
                    var session = engine.open(p, root, profileContext(p, fixture));
                    if (route.equals("playback") || route.equals("playback-fixture")) session.push("playback");
                }
            };
            if (args.length == 1 && args[0].equals("preview")) {
                open.run();
            } else {
                journal.openWhenReady(p, open, root.equals("container"));
            }
        });
    }

    private static Enhancement gear(Context context) {
        return Objects.requireNonNull(context.get(GEAR.name(), GEAR.type()));
    }

    private void enhance(ActionContext<Player> action) {
        var session = action.session();
        var displayed = action.displayed();
        if (!Boolean.TRUE.equals(displayed.get("canAttempt"))
            || session.animation(FORGE).orElseThrow().state() == AnimationPlayback.State.PLAYING) {
            return;
        }
        var current = session.state().get(GEAR).orElseThrow();
        boolean success = Boolean.TRUE.equals(displayed.get("fixture"))
            ? current.materials() % 4 == 0
            : ThreadLocalRandom.current().nextBoolean();
        var next = current.submit(gear(displayed), success);
        if (next != current) {
            var logger = getLogger();
            session.onClose(
                close -> logger.info("Undelivered forge result for " + close.sessionId() + " (" + close.reason() + "): " + next),
                shown -> shown.get("animation.forge.state") != null && next.equals(gear(shown))
                    && Boolean.TRUE.equals(shown.get("forge" + next.outcome().name()))
            );
            session.state().set(GEAR, next);
            session.animation(FORGE, AnimationPlayback.Operation.RESTART, 0);
        }
    }

    private Context profileContext(Player p, boolean fixture) {
        var initial = Context.builder().put(GEAR.name(), Enhancement.INITIAL)
            .put("fixture", fixture).put("account", p.getName()).put("nickname", fixture ? "Steve" : p.getName()).put(XP.name(), (double) p.getExp())
            .put("changes", fixture ? 2 : 0).put("names", List.of("Ari", "Kai", "Steve", "Alex", "Morgan", "Reed", "Mira", "Beau", "Ada", "Fern", "Ash", "Rowan", "Lee"));
        for (var stat : Stat.values()) {
            initial.put(stat.key().name(), attribute(p, stat.attribute));
        }
        return initial.build();
    }

    /**
     * Samples player attributes after an equipment update.
     *
     * @param event the equipment change
     * @since 1.0.0
     */
    @EventHandler
    public void equipmentChanged(EntityEquipmentChangedEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        var id = player.getUniqueId();
        var session = engine.session(player).orElse(null);
        if (session == null || !pendingEquipment.add(id)) return;
        player.getScheduler().execute(this, () -> {
            pendingEquipment.remove(id);
            if (!session.isActive()) return;
            session.state().batch(state -> {
                for (var stat : Stat.values()) {
                    state.set(stat.key(), attribute(player, stat.attribute));
                }
            });
        }, () -> pendingEquipment.remove(id), 1);
    }

    /**
     * Refreshes the session experience value after an experience change.
     *
     * @param event the experience change
     * @since 1.0.0
     */
    @EventHandler
    public void experienceChanged(org.bukkit.event.player.PlayerExpChangeEvent event) {
        sampleExperience(event.getPlayer());
    }

    /**
     * Invalidates the displayed level after a level change.
     *
     * @param event the level change
     * @since 1.0.0
     */
    @EventHandler
    public void levelChanged(org.bukkit.event.player.PlayerLevelChangeEvent event) {
        sampleExperience(event.getPlayer());
    }

    private void sampleExperience(Player player) {
        engine.session(player).ifPresent(session -> player.getScheduler().execute(this, () -> {
            if (session.isActive()) {
                session.state().set(XP, (double) player.getExp());
            }
        }, null, 1));
    }

    private void toggleGear(ActionContext<Player> action) {
        var p = action.player();
        var inventory = p.getInventory();
        var key = new NamespacedKey(this, "test-gear");
        var hand = inventory.getItemInMainHand();
        var chest = inventory.getItem(EquipmentSlot.CHEST);
        if (hand.isEmpty() && chest.isEmpty()) {
            inventory.setItemInMainHand(tagged(Material.DIAMOND_SWORD, key, p));
            inventory.setItem(EquipmentSlot.CHEST, tagged(Material.DIAMOND_CHESTPLATE, key, p));
        } else if (owned(hand, key, p) && owned(chest, key, p)) {
            inventory.setItemInMainHand(ItemStack.empty());
            inventory.setItem(EquipmentSlot.CHEST, ItemStack.empty());
        } else {
            p.sendMessage(local(p, "Clear your main hand and chest first.", "먼저 주 손과 가슴 슬롯을 비우세요."));
            action.session().refresh();
            return;
        }
        action.session().state().update(CHANGES, n -> n + 1);
        engine.invalidate(p, "equipment");
        action.session().refresh();
    }

    private static ItemStack tagged(Material material, NamespacedKey key, Player player) {
        var item = ItemStack.of(material);
        item.editMeta(meta -> meta.getPersistentDataContainer().set(key, PersistentDataType.STRING, player.getUniqueId().toString()));
        return item;
    }

    private static boolean owned(ItemStack item, NamespacedKey key, Player p) {
        return !item.isEmpty() && p.getUniqueId().toString().equals(item.getPersistentDataContainer().get(key, PersistentDataType.STRING));
    }

    private void load(ViewSession<Player> session, boolean fail) {
        var stage = new CompletableFuture<String>();
        getServer().getAsyncScheduler().runDelayed(this, ignored -> {
            if (fail) {
                stage.completeExceptionally(new IllegalStateException("Requested demo failure"));
            } else {
                stage.complete("ready");
            }
        }, 3000, java.util.concurrent.TimeUnit.MILLISECONDS);
        session.load(stage, result -> session.locals().set(STATUS, switch (result) {
            case LoadResult.Loading<String> ignored -> "loading";
            case LoadResult.Ready<String> ready -> ready.value();
            case LoadResult.Error<String> ignored -> "error";
        }));
        session.refresh();
    }

    private static ViewAction<Player> allowed(ViewAction<Player> callback) {
        return a -> {
            if (a.player().hasPermission("vieweltest.use")) {
                callback.execute(a);
            }
        };
    }

    private enum Stat {
        ATTACK(Attribute.ATTACK_DAMAGE, "Attack damage", "공격력"), ARMOR(Attribute.ARMOR, "Armor", "방어력"),
        SPEED(Attribute.ATTACK_SPEED, "Attack speed", "공격 속도"), MOVEMENT(Attribute.MOVEMENT_SPEED, "Movement speed", "이동 속도"),
        HEALTH(Attribute.MAX_HEALTH, "Maximum health", "최대 체력");
        final Attribute attribute;
        final String english, korean;

        Stat(Attribute attribute, String english, String korean) {
            this.attribute = attribute;
            this.english = english;
            this.korean = korean;
        }

        StateKey<Double> key() {
            return StateKey.decimal("stat." + name().toLowerCase(Locale.ROOT));
        }
    }

    private static double attribute(Player p, Attribute attribute) {
        return Objects.requireNonNull(p.getAttribute(attribute)).getValue();
    }

    private static String local(Player p, String english, String korean) {
        return p.locale().getLanguage().equals("ko") ? korean : english;
    }

    private static Context journalContext(Player player, Context c) {
        boolean fixture = Boolean.TRUE.equals(c.get("fixture"));
        var out = c.toBuilder();
        double hp = player.getHealth(), max = attribute(player, Attribute.MAX_HEALTH);
        double xp = fixture ? 0.68 : player.getExp();
        out.put("level", fixture ? 28 : player.getLevel()).put("healthFraction", hp / max).put("xp", xp)
            .put("hp", String.format(Locale.ROOT, "%.0f / %.0f", hp, max)).put("percent", Math.round(xp * 100) + "%");
        int i = 0;
        for (var stat : Stat.values()) {
            double v = fixture ? List.of(12., 20., 1.6, .10, 20.).get(i) : attribute(player, stat.attribute);
            out.put("read" + i, String.format(Locale.ROOT, i == 3 ? "%.2f" : "%.1f", v));
            i++;
        }
        int page = Objects.requireNonNullElse(c.get("page", Integer.class), 0);
        int count = c.get("names") instanceof List<?> names ? names.size() : 0;
        out.put("pageLabel", (page + 1) + " / " + Math.max(1, Math.ceilDiv(count, 5)));
        for (int n = 0; n < 5; n++) {
            out.put("row" + n, page * 5 + n < count).put("num" + n, String.format(Locale.ROOT, "%02d", page * 5 + n + 1));
        }
        for (var slot : List.of(EquipmentSlot.HAND, EquipmentSlot.OFF_HAND, EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) {
            boolean empty = player.getInventory().getItem(slot).isEmpty();
            out.put("gear" + slot.name(), empty ? local(player, "Empty", "비어 있음") : local(player, "Equipped", "착용 중"));
        }
        String status = Objects.requireNonNullElse(c.get("status", String.class), "idle");
        for (String key : List.of("idle", "loading", "ready", "error")) {
            out.put(key, status.equals(key));
        }
        var gear = gear(c);
        int previous = gear.level() - (gear.outcome() == Enhancement.Outcome.SUCCESS ? 1 : 0);
        int attack = gear.attack() - (gear.level() - previous) * 2;
        var attempt = switch (gear.outcome()) {
            case READY -> local(player, "Enhance", "강화");
            case SUCCESS -> local(player, "Enhance again", "추가 강화");
            case FAILURE -> local(player, "Retry", "재시도");
        };
        boolean available = gear.materials() >= Enhancement.COST;
        out.put("levelRange", "+" + previous + " ➜ +" + (previous + 1))
            .put("attackRange", attack + " ➜ " + (attack + 2))
            .put("cost", Enhancement.COST + " / " + gear.materials())
            .put("demoAttack", gear.attack())
            .put("demoLevel", gear.level())
            .put("forgingLabel", local(player, "Forging…", "강화 중…"))
            .put("attemptLabel", available ? attempt : local(player, "No materials", "재료 부족"));
        out.put("playingLabel", local(player, "Running", "재생 중"))
            .put("pausedLabel", local(player, "Paused", "일시 중단"))
            .put("stoppedLabel", local(player, "Stopped", "종료"));
        out.put("readyFraction", status.equals("ready") ? 1. : 0.);
        return out.build();
    }

    @Override
    public synchronized void onDisable() {
        releaseResources();
    }

    private void releaseResources() {
        if (engine != null) {
            engine.close();
            engine = null;
        }
        if (pack != null) {
            pack.close();
            pack = null;
        }
    }
}
