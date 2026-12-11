package io.github.toxicity188.viewel.demo;

import io.github.toxicity188.gaml.GamlBuilder;
import io.github.toxicity188.itemel.paper.PaperItemel;
import io.github.toxicity188.lexel.Lexel;
import io.github.toxicity188.lexel.context.Context;
import io.github.toxicity188.viewel.action.ActionContext;
import io.github.toxicity188.viewel.action.ViewAction;
import io.github.toxicity188.viewel.animation.Timeline;
import io.github.toxicity188.viewel.definition.ViewBundle;
import io.github.toxicity188.viewel.definition.ViewelGaml;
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
import java.util.stream.Stream;

/**
 * Permission-gated native Dialog reference consumer.
 */
public final class ViewelTest extends JavaPlugin implements Listener {
    /**
     * Creates the reference plugin for the Paper plugin loader.
     */
    public ViewelTest() {
    }

    private static final StateKey<Integer> MAP_STEP = new StateKey<>("mapStep", Integer.class);
    private static final StateKey<String> NAME = new StateKey<>("nickname", String.class);
    private static final StateKey<Integer> CHANGES = new StateKey<>("changes", Integer.class);
    private static final StateKey<Double> XP = new StateKey<>("xp", Double.class);
    private static final StateKey<Long> FROZEN = new StateKey<>("frozen", Long.class);
    private static final StateKey<Long> OFFSET = new StateKey<>("offset", Long.class);
    private static final StateKey<String> STATUS = new StateKey<>("status", String.class);
    private static final Timeline<Integer> FRAMES = new Timeline<>(List.of(0, 1, 2, 3, 4, 5, 6, 7), 10, 2);
    private PaperViewel engine;
    private volatile JournalPack pack;
    private ViewBundle definitions;
    private final Set<UUID> pendingEquipment = java.util.concurrent.ConcurrentHashMap.newKeySet();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        try {
            pack = new JournalPack(this);
        } catch (java.io.IOException error) {
            throw new IllegalStateException(error);
        }
        var lexel = Lexel.<Player>builder().localeProvider(Player::locale).create();
        var itemel = PaperItemel.builder(lexel).create();
        var frames = Stream.of("emerald", "amethyst_shard", "diamond", "gold_ingot", "iron_ingot", "lapis_lazuli", "redstone", "quartz").map(material ->
            itemel.itemBuilder().material("minecraft:" + material).name("<gold>[context:nickname]").lore("<gray>Character journal").build()).toList();
        var emptySlot = itemel.itemBuilder().material("minecraft:gray_stained_glass_pane").name("<gray>Empty slot").lore("<dark_gray>Equipment").build();
        var builder = PaperViewel.builder(this, lexel, itemel)
            .canvas(pack.style())
            .renderContext(ViewelTest::journalContext)
            .computed(new ComputedState.Value<>(new StateKey<>("fraction", Double.class), List.of("animation.elapsed", "offset", "frozen"),
                c -> Timeline.interpolate(0, 1, Math.min(elapsed(c), 159) / 159.0, true)))
            .computed(new ComputedState.Value<>(new StateKey<>("hasPrevious", Boolean.class), List.of("page"),
                c -> Objects.requireNonNullElse(c.get("page", Integer.class), 0) > 0))
            .computed(new ComputedState.Value<>(new StateKey<>("hasNext", Boolean.class), List.of("names", "page"),
                c -> c.get("names") instanceof List<?> names && (long) (Objects.requireNonNullElse(c.get("page", Integer.class), 0) + 1) * 5 < names.size()))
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
            .computed(new ComputedState.Value<>(new StateKey<>("changesLabel", String.class), List.of("changes"),
                c -> String.valueOf(Objects.requireNonNullElse(c.get("changes", Integer.class), 0))))
            .textProvider("demo:vitals", _ -> (p, _) -> Component.text(String.format(Locale.ROOT,
                local(p, "Health %.1f / %.1f   •   Level %d   •   XP %.0f%%", "체력 %.1f / %.1f   •   레벨 %d   •   경험치 %.0f%%"),
                p.getHealth(), attribute(p, Attribute.MAX_HEALTH), p.getLevel(), 100.0 * p.getExp())))
            .textProvider("demo:attribute", node -> {
                var stat = Stat.valueOf(Objects.requireNonNull(node.asMapping().get("key")).asScalar().asString().toUpperCase(Locale.ROOT));
                return (p, c) -> Component.text(local(p, stat.english, stat.korean) + "   " +
                    String.format(Locale.ROOT, "%.3f", c.get(stat.key().name(), Double.class)));
            })
            .textProvider("demo:progress", _ -> (p, c) -> {
                long tick = elapsed(c);
                double progress = Timeline.interpolate(0, 100, Math.min(tick, 159) / 159.0, true);
                return Component.text(local(p, "Progress", "진행률") + "   " + Math.round(progress) + "%");
            })
            .textProvider("demo:frame", _ -> (p, c) -> Component.text(local(p, "Frame ", "프레임 ") +
                (1 + FRAMES.at(elapsed(c))) + " / 8 · " + Math.min(160, elapsed(c)) + " ticks"))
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
            .itemProvider("demo:equipment", node -> {
                var slot = EquipmentSlot.valueOf(Objects.requireNonNull(node.asMapping().get("slot")).asScalar().asString());
                return (p, c) -> {
                    var item = p.getInventory().getItem(slot);
                    if (!item.isEmpty()) return item;
                    var empty = emptySlot.build(p, c);
                    empty.editMeta(meta -> meta.displayName(Component.text(local(p, "Empty slot", "빈 슬롯"))));
                    return empty;
                };
            })
            .itemProvider("demo:frame-item", _ -> (p, c) -> frames.get(FRAMES.at(elapsed(c))).build(p, c))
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
            .callback("demo:pause", allowed(a -> {
                var locals = a.session().locals();
                var frozen = locals.get(FROZEN);
                if (frozen.isPresent()) {
                    locals.set(OFFSET, a.session().frameTicks() - frozen.get());
                    locals.remove(FROZEN);
                } else {
                    locals.set(FROZEN, (a.session().frameTicks() - locals.get(OFFSET).orElse(0L)) % 160);
                }
                a.session().refresh();
            }))
            .callback("demo:restart", allowed(a -> {
                a.session().locals().remove(FROZEN);
                a.session().locals().set(OFFSET, a.session().frameTicks());
                a.session().refresh();
            }))
            .callback("demo:stop", allowed(a -> {
                a.session().locals().set(FROZEN, 160L);
                a.session().refresh();
            }))
            .callback("demo:load", allowed(a -> load(a.session(), false)))
            .callback("demo:fail", allowed(a -> load(a.session(), true)));
        engine = builder.create();
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getPluginManager().registerEvents(new ContainerProbe(engine), this);
        try (var reader = new InputStreamReader(Objects.requireNonNull(getResource("profile.yml")), StandardCharsets.UTF_8)) {
            var gaml = ViewelGaml.registerDefinitions(new GamlBuilder()).create();
            definitions = Objects.requireNonNull(gaml.fromYaml(reader, ViewBundle.class));
            engine.reload(definitions);
        } catch (java.io.IOException e) {
            throw new IllegalStateException("Cannot load profile.yml", e);
        }
        registerCommand("vieweltest", (source, args) -> {
            if (!(source.getSender() instanceof Player p) || !p.hasPermission("vieweltest.use")) return;
            if (args.length == 1 && args[0].equals("container-probe")) {
                ContainerProbe.open(engine, p, profileContext(p, false));
                return;
            }
            if (args.length == 1 && args[0].equals("sample-frame")) {
                engine.session(p).filter(s -> s.state().get(new StateKey<>("fixture", Boolean.class)).orElse(false)).ifPresent(s -> {
                    s.locals().batch(state -> {
                        state.remove(FROZEN);
                        state.set(OFFSET, s.frameTicks() - 100L);
                    });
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
                    candidate = new JournalPack(this);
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
                    var key = new StateKey<>("refreshProbe", Integer.class);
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
                    for (var stat : Stat.values()) {
                        p.sendMessage(stat.name() + " state=" + s.state().get(stat.key()).orElseThrow()
                            + " live=" + attribute(p, stat.attribute));
                    }
                });
                return;
            }
            boolean fixture = args.length == 1 && args[0].equals("fixture");
            var route = args.length == 1 ? args[0] : "";
            var root = switch (route) {
                case "container", "raster" -> route;
                default -> "profile";
            };
            var journal = pack;
            var previous = engine.session(p);
            Runnable open = () -> {
                if (pack == journal && engine.session(p).equals(previous)) openProfile(p, fixture, root);
            };
            if (args.length == 1 && args[0].equals("preview")) open.run();
            else journal.openWhenReady(p, open, root.equals("container"));
        });
    }

    private void openProfile(Player p, boolean fixture, String root) {
        engine.open(p, root, profileContext(p, fixture));
    }

    private Context profileContext(Player p, boolean fixture) {
        var initial = Context.builder().put("fixture", fixture).put("account", p.getName()).put("nickname", fixture ? "Steve" : p.getName()).put(XP.name(), (double) p.getExp())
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
     */
    @EventHandler
    public void experienceChanged(org.bukkit.event.player.PlayerExpChangeEvent event) {
        sampleExperience(event.getPlayer());
    }

    /**
     * Invalidates the displayed level after a level change.
     *
     * @param event the level change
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
            return new StateKey<>("stat." + name().toLowerCase(Locale.ROOT), Double.class);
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
        long time = elapsed(c);
        boolean live = !fixture && c.get("frozen") == null;
        out.put("livePlayback", live).put("sampledPlayback", !live);
        int frame = FRAMES.at(time);
        out.put("frameNumber", frame + 1).put("playback", time >= 160 ? local(player, "Stopped", "종료") : c.get("frozen") != null ? local(player, "Paused", "일시 중단") : local(player, "Running", "재생 중"));
        for (int n = 0; n < 8; n++) {
            out.put("frame" + n, !live && n == frame);
        }
        out.put("readyFraction", status.equals("ready") ? 1. : 0.);
        return out.build();
    }

    private static long clock(Context c) {
        return Objects.requireNonNullElse(c.get("animation.elapsed", Long.class), 0L);
    }

    private static long elapsed(Context c) {
        return Objects.requireNonNullElseGet(c.get(FROZEN.name(), Long.class),
            () -> Math.max(0, clock(c) - Objects.requireNonNullElse(c.get(OFFSET.name(), Long.class), 0L)) % 160);
    }

    @Override
    public synchronized void onDisable() {
        if (engine != null) {
            engine.close();
        }
        if (pack != null) {
            pack.close();
        }
    }
}
