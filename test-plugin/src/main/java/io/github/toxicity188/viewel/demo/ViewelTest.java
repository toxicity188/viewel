package io.github.toxicity188.viewel.demo;

import io.github.toxicity188.gaml.GamlBuilder;
import io.github.toxicity188.itemel.paper.PaperItemel;
import io.github.toxicity188.lexel.Lexel;
import io.github.toxicity188.lexel.context.Context;
import io.github.toxicity188.viewel.*;
import io.github.toxicity188.viewel.paper.PaperViewel;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import io.papermc.paper.event.entity.EntityEquipmentChangedEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

/** Permission-gated native Dialog reference consumer. */
public final class ViewelTest extends JavaPlugin implements Listener {
    private static final StateKey<String> NAME = new StateKey<>("nickname", String.class);
    private static final StateKey<Integer> CHANGES = new StateKey<>("changes", Integer.class);
    private static final StateKey<Long> FROZEN = new StateKey<>("frozen", Long.class);
    private static final StateKey<Long> OFFSET = new StateKey<>("offset", Long.class);
    private static final StateKey<String> STATUS = new StateKey<>("status", String.class);
    private static final Timeline<Integer> FRAMES = new Timeline<>(List.of(0,1,2),10,4);
    private PaperViewel engine;
    private final Set<UUID> pendingEquipment = new HashSet<>();

    @Override public void onEnable() {
        var lexel = Lexel.<Player>builder().localeProvider(Player::locale).create();
        var itemel = PaperItemel.builder(lexel).create();
        var frames = List.of("emerald","diamond","amethyst_shard").stream().map(material ->
                itemel.itemBuilder().material("minecraft:" + material).name("<aqua>[context:nickname]").build()).toList();
        var builder = PaperViewel.builder(this,lexel,itemel)
                .textProvider("demo:name", node -> (p,c) -> {
                    var alias = Objects.requireNonNullElse(c.get("nickname",String.class),p.getName());
                    return Component.text(alias.equals(p.getName()) ? alias : alias + " · " + p.getName());
                })
                .computed(new ComputedState.Value<>(new StateKey<>("changesLabel",String.class),List.of("changes"),
                        c -> String.valueOf(Objects.requireNonNullElse(c.get("changes",Integer.class),0))))
                .textProvider("demo:vitals", node -> (p,c) -> Component.text(String.format(Locale.ROOT,
                        local(p,"Health %.1f / %.1f   •   Level %d","체력 %.1f / %.1f   •   레벨 %d"),
                        p.getHealth(),attribute(p,Attribute.MAX_HEALTH),p.getLevel())))
                .textProvider("demo:attribute", node -> {
                    var stat = Stat.valueOf(Objects.requireNonNull(node.asMapping().get("key")).asScalar().asString().toUpperCase(Locale.ROOT));
                    return (p,c) -> Component.text(local(p,stat.english,stat.korean) + "   " +
                            String.format(Locale.ROOT,"%.3f",c.get(stat.key().name(),Double.class)));
                })
                .textProvider("demo:progress", node -> (p,c) -> {
                    long tick = elapsed(c);
                    double progress = Timeline.interpolate(0,100,Math.min(tick,119)/119.0,true);
                    return Component.text(local(p,"Progress","진행률") + "   " + Math.round(progress) + "%");
                })
                .textProvider("demo:frame", node -> (p,c) -> Component.text(local(p,"Frame ","프레임 ") +
                        (1 + FRAMES.at(elapsed(c))) + " / 3   ·   " + Math.min(120,elapsed(c)) + " ticks"))
                .textProvider("demo:status", node -> (p,c) -> Component.text(switch (Objects.requireNonNullElse(c.get("status",String.class),"idle")) {
                    case "loading" -> local(p,"Loading…","불러오는 중…");
                    case "ready" -> local(p,"Ready","준비 완료");
                    case "error" -> local(p,"Error — retry available","오류 — 재시도 가능");
                    default -> local(p,"Idle","대기");
                }))
                .itemProvider("demo:head", node -> (p,c) -> {
                    var head = ItemStack.of(Material.PLAYER_HEAD);
                    head.editMeta(SkullMeta.class,meta -> meta.setOwningPlayer(p));
                    return head;
                })
                .itemProvider("demo:equipment", node -> {
                    var slot = EquipmentSlot.valueOf(Objects.requireNonNull(node.asMapping().get("slot")).asScalar().asString());
                    return (p,c) -> {
                        var item = p.getInventory().getItem(slot);
                        if (!item.isEmpty()) return item;
                        var empty = ItemStack.of(Material.GRAY_STAINED_GLASS_PANE);
                        empty.editMeta(meta -> meta.displayName(Component.text(local(p,"Empty slot","빈 슬롯"))));
                        return empty;
                    };
                })
                .itemProvider("demo:frame-item", node -> (p,c) -> frames.get(FRAMES.at(elapsed(c))).build(p,c))
                .callback("demo:equip", allowed(this::toggleGear))
                .callback("demo:save", allowed(a -> {
                    var name = String.class.cast(a.session().inputs().get("nickname")).strip();
                    if (name.isEmpty()) { a.player().sendMessage(local(a.player(),"Enter a name.","이름을 입력하세요.")); a.session().refresh(); return; }
                    a.session().state().set(NAME,name);
                    a.session().back();
                }))
                .callback("demo:pause", allowed(a -> {
                    var locals = a.session().locals();
                    var frozen = locals.get(FROZEN);
                    if (frozen.isPresent()) {
                        locals.set(OFFSET,a.session().frameTicks() - frozen.get());
                        locals.remove(FROZEN);
                    } else locals.set(FROZEN,a.session().frameTicks() - locals.get(OFFSET).orElse(0L));
                    a.session().refresh();
                }))
                .callback("demo:restart", allowed(a -> {
                    a.session().locals().remove(FROZEN);
                    a.session().locals().set(OFFSET,a.session().frameTicks());
                    a.session().refresh();
                }))
                .callback("demo:stop", allowed(a -> { a.session().locals().set(FROZEN,120L); a.session().refresh(); }))
                .callback("demo:load", allowed(a -> load(a.session(),false)))
                .callback("demo:fail", allowed(a -> load(a.session(),true)));
        engine = builder.create();
        getServer().getPluginManager().registerEvents(this,this);
        try (var reader = new InputStreamReader(Objects.requireNonNull(getResource("profile.yml")),StandardCharsets.UTF_8)) {
            var gaml = ViewelGaml.registerDefinitions(new GamlBuilder()).create();
            engine.reload(Objects.requireNonNull(gaml.fromYaml(reader,ViewBundle.class)).definitions());
        } catch (java.io.IOException e) { throw new IllegalStateException("Cannot load profile.yml",e); }
        registerCommand("vieweltest",(source,args) -> {
            if (!(source.getSender() instanceof Player p) || !p.hasPermission("vieweltest.use")) return;
            if (args.length == 1 && args[0].equals("refresh")) {
                engine.session(p).ifPresent(ViewSession::refresh);
                return;
            }
            if (args.length == 1 && args[0].equals("invalidate")) {
                for (int i=0;i<3;i++) engine.invalidate(p,"equipment");
                return;
            }
            if (args.length == 1 && args[0].equals("burst")) {
                engine.session(p).ifPresent(s -> {
                    var key = new StateKey<>("refreshProbe",Integer.class);
                    for (int i=0;i<8;i++) {
                        s.locals().set(key,s.locals().get(key).orElse(0)+1);
                        s.refresh();
                    }
                });
                return;
            }
            if (args.length == 1 && args[0].equals("debug")) {
                engine.session(p).ifPresent(s -> {
                    p.sendMessage(s.id() + " " + s.diagnostics() + " " + s.locals().snapshot().values());
                    for (var stat : Stat.values()) p.sendMessage(stat.name() + " state=" + s.state().get(stat.key()).orElseThrow()
                            + " live=" + attribute(p,stat.attribute));
                });
                return;
            }
            var initial = Context.builder().put("account",p.getName()).put("nickname",p.getName())
                    .put("changes",0).put("names",java.util.stream.IntStream.rangeClosed(1,20).boxed().toList());
            for (var stat : Stat.values()) initial.put(stat.key().name(),attribute(p,stat.attribute));
            engine.open(p,"profile",initial.build());
        });
    }

    @EventHandler public void equipmentChanged(EntityEquipmentChangedEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        var id = player.getUniqueId();
        var session = engine.session(player).orElse(null);
        if (session == null || !pendingEquipment.add(id)) return;
        getServer().getScheduler().runTask(this,() -> {
            pendingEquipment.remove(id);
            if (!session.isActive()) return;
            session.state().batch(state -> {
                for (var stat : Stat.values()) state.set(stat.key(),attribute(player,stat.attribute));
            });
        });
    }

    private void toggleGear(ActionContext<Player> action) {
        var p = action.player();
        var inventory = p.getInventory();
        var key = new NamespacedKey(this,"test-gear");
        var hand = inventory.getItemInMainHand();
        var chest = inventory.getItem(EquipmentSlot.CHEST);
        if (hand.isEmpty() && chest.isEmpty()) {
            inventory.setItemInMainHand(tagged(Material.DIAMOND_SWORD,key,p));
            inventory.setItem(EquipmentSlot.CHEST,tagged(Material.DIAMOND_CHESTPLATE,key,p));
        } else if (owned(hand,key,p) && owned(chest,key,p)) {
            inventory.setItemInMainHand(ItemStack.empty());
            inventory.setItem(EquipmentSlot.CHEST,ItemStack.empty());
        } else {
            p.sendMessage(local(p,"Clear your main hand and chest first.","먼저 주 손과 가슴 슬롯을 비우세요."));
            action.session().refresh();
            return;
        }
        action.session().state().update(CHANGES,n -> n + 1);
        engine.invalidate(p,"equipment");
        action.session().refresh();
    }

    private static ItemStack tagged(Material material, NamespacedKey key, Player player) {
        var item = ItemStack.of(material);
        item.editMeta(meta -> meta.getPersistentDataContainer().set(key,PersistentDataType.STRING,player.getUniqueId().toString()));
        return item;
    }
    private static boolean owned(ItemStack item, NamespacedKey key, Player p) {
        return !item.isEmpty() && p.getUniqueId().toString().equals(item.getPersistentDataContainer().get(key,PersistentDataType.STRING));
    }
    private void load(ViewSession<Player> session, boolean fail) {
        var stage = new CompletableFuture<String>();
        getServer().getScheduler().runTaskLaterAsynchronously(this,() -> {
            if (fail) stage.completeExceptionally(new IllegalStateException("Requested demo failure"));
            else stage.complete("ready");
        },60);
        session.load(stage,result -> session.locals().set(STATUS,switch (result) {
            case LoadResult.Loading<String> ignored -> "loading";
            case LoadResult.Ready<String> ready -> ready.value();
            case LoadResult.Error<String> ignored -> "error";
        }));
        session.refresh();
    }
    private static Consumer<ActionContext<Player>> allowed(Consumer<ActionContext<Player>> callback) {
        return a -> { if (a.player().hasPermission("vieweltest.use")) callback.accept(a); };
    }
    private enum Stat {
        ATTACK(Attribute.ATTACK_DAMAGE,"Attack damage","공격력"), ARMOR(Attribute.ARMOR,"Armor","방어력"),
        SPEED(Attribute.ATTACK_SPEED,"Attack speed","공격 속도"), MOVEMENT(Attribute.MOVEMENT_SPEED,"Movement speed","이동 속도"),
        HEALTH(Attribute.MAX_HEALTH,"Maximum health","최대 체력");
        final Attribute attribute; final String english, korean;
        Stat(Attribute attribute,String english,String korean) { this.attribute=attribute; this.english=english; this.korean=korean; }
        StateKey<Double> key() { return new StateKey<>("stat." + name().toLowerCase(Locale.ROOT),Double.class); }
    }
    private static double attribute(Player p,Attribute attribute) { return Objects.requireNonNull(p.getAttribute(attribute)).getValue(); }
    private static String local(Player p,String english,String korean) { return p.locale().getLanguage().equals("ko") ? korean : english; }
    private static long clock(Context c) { return Objects.requireNonNullElse(c.get("animation.elapsed",Long.class),0L); }
    private static long elapsed(Context c) {
        return Objects.requireNonNullElseGet(c.get(FROZEN.name(),Long.class),
                () -> Math.max(0,clock(c) - Objects.requireNonNullElse(c.get(OFFSET.name(),Long.class),0L)));
    }
    @Override public void onDisable() { if (engine != null) engine.close(); }
}
