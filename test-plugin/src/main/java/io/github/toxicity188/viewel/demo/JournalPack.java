/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.demo;

import com.sun.net.httpserver.HttpServer;
import io.github.toxicity188.gaml.Gaml;
import io.github.toxicity188.lexel.context.Context;
import io.github.toxicity188.viewel.layout.CanvasLayout;
import io.github.toxicity188.viewel.pack.*;
import io.github.toxicity188.viewel.paper.PaperCanvas;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.object.ObjectContents;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.io.InputStreamReader;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.*;

/**
 * Local development pack host. Each request serves the same immutable archive.
 */
final class JournalPack implements Listener, AutoCloseable {
    private static final List<String> SKINS = List.of("alex", "ari", "efe", "kai", "makena", "noor", "steve", "sunny", "zuri");
    final HttpServer server;
    final String hash, url;
    final UUID id;
    final BitmapFont.Result catalog;
    private final FontMetrics fontMetrics;
    private final Map<String, Component> symbols = new HashMap<>();
    final Set<UUID> ready = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private final Map<UUID, Runnable> pendingOpen = new java.util.concurrent.ConcurrentHashMap<>();
    final JavaPlugin plugin;
    private final int portraitSize;
    private final Map<Integer, RasterFont> rasterFonts = new TreeMap<>();
    private final Map<UUID, java.util.concurrent.CompletableFuture<Optional<RasterFont.Rendered>>> faces = new java.util.concurrent.ConcurrentHashMap<>();

    JournalPack(JavaPlugin plugin, Gaml gaml) throws IOException {
        this.plugin = plugin;
        portraitSize = plugin.getConfig().getInt("portrait-size", 48);
        if (portraitSize < 8 || portraitSize > 48 || portraitSize % 8 != 0) {
            throw new IllegalArgumentException("portrait-size must be a multiple of 8 between 8 and 48 logical pixels");
        }
        Map<String, BitmapFont.Sprite> sprites;
        var root = plugin.getDataFolder().toPath().resolve("journal");
        if (Files.isDirectory(root)) {
            try (var in = Files.newBufferedReader(root.resolve("assets.yml"))) {
                sprites = Objects.requireNonNull(gaml.fromYaml(in, AssetCatalog.class)).load(root);
            }
        } else {
            try (var in = new InputStreamReader(Objects.requireNonNull(plugin.getResource("journal/assets.yml")), StandardCharsets.UTF_8)) {
                sprites = Objects.requireNonNull(gaml.fromYaml(in, AssetCatalog.class))
                    .load(path -> Objects.requireNonNull(plugin.getResource("journal/" + path)));
            }
        }
        if (!sprites.keySet().containsAll(Set.of("panel", "button", "disabled", "selected", "progress", "track", "armor", "attack", "health", "timer", "empty", "gem", "slot", "head"))) {
            throw new IllegalArgumentException("Missing RPG skin sprite");
        }
        var panel = NineSlice.tile(sprites.get("panel").image(), 2, 352, 224);
        var compiler = BitmapFont.compiler("viewel")
            .sprites(sprites)
            .sprite("journal_left", panel.getSubimage(0, 0, 176, 224), 224, 7)
            .sprite("journal_right", panel.getSubimage(176, 0, 176, 224), 224, 7)
            .nineSlice("editor_header", "panel", 2, 176, 45)
            .sprite("chest_header", NineSlice.tile(sprites.get("panel").image(), 2, 176, 14), 14, 12)
            .nineSlice("forge_item", "card_110_90_0", 4, 110, 108)
            .nineSlice("forge_left", "card_208_90_0", 4, 176, 108)
            .nineSlice("forge_right", "card_208_90_176", 4, 32, 108)
            .segments("button", "disabled", "selected", "progress", "track", "healthbar", "experience");
        for (int width : new int[]{79, 88, 102, 104, 154, 157, 159}) {
            compiler.button(width, "button", "selected", "disabled", "danger");
        }
        for (int i = 0; i < 18; i++) {
            String file = "minecraft:entity/player/" + (i < 9 ? "slim/" : "wide/") + SKINS.get(i % 9) + ".png";
            compiler.reference("portrait_" + i, new BitmapFont.SheetGlyph(file, 8, 8, 1, 1, 0xe710 + i, portraitSize, 7, 8, 8));
        }
        catalog = compiler.compile();
        symbols.putAll(catalog.components(Key.key("viewel", "journal")));
        try (var input = Objects.requireNonNull(plugin.getResource("journal/caption.metrics"))) {
            fontMetrics = FontMetrics.vanilla26_4()
                .withBitmap(Key.key("viewel", "journal"), catalog)
                .withRanges(Key.key("viewel", "caption"), input, Key.key("minecraft", "default"));
        }
        var font = Key.key("viewel", "journal");
        symbols.put("rename_panel", Component.empty()
            .append(Component.text(BitmapFont.space(-60)).font(font))
            .append(glyph("rename_border"))
            .append(Component.text(BitmapFont.space(60 - catalog.glyphs().get("rename_border").advance())).font(font))
            .append(glyph("rename_panel")));
        var target = ResourcePack.Target.find(Bukkit.getMinecraftVersion()).orElseThrow(() -> new IOException("Unknown Minecraft pack target: " + Bukkit.getMinecraftVersion()));
        var entries = ResourcePack.builder().merge(catalog.pack());
        var heights = new TreeMap<Integer, Integer>();
        heights.put(1, 32);
        heights.put(2, 16);
        heights.merge(portraitSize / 8, 8, Math::max);
        for (var variant : heights.entrySet()) {
            int scale = variant.getKey();
            var raster = RasterFont.compile(Key.key("viewel", "raster_" + scale), variant.getValue(), scale, 0xe100);
            rasterFonts.put(scale, raster);
            entries.merge(raster.catalog().pack());
        }
        JournalPlayback.compile(sprites, entries, symbols);
        for (var name : List.of("caption.json", "caption_ko.png")) {
            try (var source = Objects.requireNonNull(plugin.getResource("journal/" + name))) {
                var folder = name.endsWith(".json") ? "font/" : "textures/font/";
                entries.add("assets/viewel/" + folder + name, source.readAllBytes());
            }
        }
        var warning = plugin.getConfig().getString("dialog-warning", "SHOW");
        var pack = entries.build().withDialogWarning(ResourcePack.DialogWarning.valueOf(warning));
        if (plugin.getConfig().getBoolean("hide-canvas-focus-border")) pack = pack.withHiddenFocusBorder(target);
        var bytes = pack.zip(target);
        hash = ResourcePack.sha1(bytes);
        id = UUID.nameUUIDFromBytes(hash.getBytes(StandardCharsets.US_ASCII));
        var directory = Files.createDirectories(plugin.getDataFolder().toPath());
        var temp = Files.createTempFile(directory, "journal-", ".tmp");
        try {
            Files.write(temp, bytes);
            Files.move(temp, directory.resolve(hash + ".zip"), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 8);
        String path = "/" + hash + ".zip";
        server.createContext(path, exchange -> {
            try (exchange) {
                if (!exchange.getRequestMethod().equals("GET") || !path.equals(exchange.getRequestURI().toString())) {
                    exchange.sendResponseHeaders(404, -1);
                    return;
                }
                exchange.getResponseHeaders().set("Content-Type", "application/zip");
                exchange.sendResponseHeaders(200, bytes.length);
                exchange.getResponseBody().write(bytes);
            }
        });
        url = "http://127.0.0.1:" + server.getAddress().getPort() + path;
        try {
            server.start();
            Bukkit.getPluginManager().registerEvents(this, plugin);
            plugin.getLogger().info("Journal pack " + hash + " (" + bytes.length + " bytes), " + url);
        } catch (RuntimeException failure) {
            close();
            throw failure;
        }
    }

    void openWhenReady(Player p, Runnable open, boolean plainFallback) {
        var playerId = p.getUniqueId();
        var skin = p.getPlayerProfile().getTextures().getSkin();
        boolean fixture = !Bukkit.getOnlineMode() && plugin.getConfig().getBoolean("offline-portrait-fixture");
        if (skin != null || fixture) {
            faces.computeIfAbsent(playerId, ignored -> {
                var result = new java.util.concurrent.CompletableFuture<Optional<RasterFont.Rendered>>();
                Bukkit.getAsyncScheduler().runNow(plugin, _ -> {
                    try {
                        Raster pixels;
                        if (skin != null) {
                            pixels = JournalPortrait.load(skin);
                        } else {
                            var path = plugin.getDataFolder().toPath().resolve("test-skins").resolve(playerId + ".png");
                            try (var input = Files.newInputStream(path)) {
                                pixels = JournalPortrait.decode(input);
                            }
                        }
                        result.complete(Optional.of(rasterFonts.get(portraitSize / 8).render(pixels)));
                    } catch (IOException | RuntimeException failure) {
                        plugin.getLogger().fine("Player portrait unavailable: " + failure.getMessage());
                        result.complete(Optional.empty());
                    }
                });
                return result;
            });
        }
        Runnable present = () -> {
            var face = faces.get(playerId);
            if (face == null || face.isDone()) {
                open.run();
            } else {
                face.thenRun(() -> p.getScheduler().execute(plugin, open, null, 1));
            }
        };
        if (ready.contains(playerId)) {
            present.run();
        } else if (pendingOpen.put(playerId, () -> {
            if (plainFallback || ready.contains(playerId)) {
                present.run();
                return;
            }
            p.sendPlainMessage(p.locale().getLanguage().equals("ko")
                ? "리소스팩을 적용하지 못했습니다. /vieweltest 명령으로 다시 시도하세요."
                : "The journal pack did not load. Run /vieweltest to try again.");
        }) == null) {
            try {
                offer(p);
            } catch (RuntimeException failure) {
                pendingOpen.remove(playerId);
                throw failure;
            }
        }
    }

    void offer(Player p) {
        ready.remove(p.getUniqueId());
        p.addResourcePack(id, url, HexFormat.of().parseHex(hash), "Viewel RPG journal", false);
    }

    /**
     * Offers an unserved loopback path for the real failed-download fallback check.
     */
    void offerMissing(Player p) {
        ready.remove(p.getUniqueId());
        p.addResourcePack(id, url + ".missing", new byte[20], "Viewel failed-download test", false);
    }

    @EventHandler
    public void status(PlayerResourcePackStatusEvent e) {
        if (!id.equals(e.getID())) return;
        var player = e.getPlayer();
        var playerId = player.getUniqueId();
        if (e.getStatus() == PlayerResourcePackStatusEvent.Status.SUCCESSFULLY_LOADED) {
            ready.add(playerId);
            var open = pendingOpen.remove(playerId);
            if (open != null && player.hasPermission("vieweltest.use")) {
                open.run();
            }
        } else {
            ready.remove(playerId);
            switch (e.getStatus()) {
                case ACCEPTED, DOWNLOADED -> {}
                default -> {
                    var pending = pendingOpen.remove(playerId);
                    if (pending != null && player.hasPermission("vieweltest.use")) {
                        pending.run();
                    }
                }
            }
        }
        plugin.getLogger().info("Journal pack " + e.getPlayer().getName() + " " + e.getStatus() + " " + hash);
    }

    @EventHandler
    public void quit(PlayerQuitEvent e) {
        faces.remove(e.getPlayer().getUniqueId());
        pendingOpen.remove(e.getPlayer().getUniqueId());
        ready.remove(e.getPlayer().getUniqueId());
    }

    Component glyph(String name) {
        return Objects.requireNonNull(symbols.get(name), "Unknown journal sprite: " + name);
    }

    PaperCanvas style() {
        var sprites = new PaperCanvas.SpriteCatalog() {
            @Override
            public Component formButton(Component label) {
                return Component.empty().append(glyph("gem_8")).append(Component.space()).append(label);
            }

            @Override
            public Key buttonFont() {
                return Key.key("viewel", "caption");
            }

            @Override
            public FontMetrics fontMetrics() {
                return fontMetrics;
            }

            @Override
            public RasterFont.Rendered measured(String name, CanvasLayout.Rect bounds, Context context) {
                int size = switch (name) {
                    case "map_small" -> 8;
                    case "map_double" -> 16;
                    case "map_large" -> 32;
                    case "map_wide" -> 24;
                    default -> 0;
                };
                return size == 0 ? null : mapTile(size, Objects.requireNonNullElse(context.get("mapStep", Integer.class), 0));
            }

            public boolean contains(String name) {
                return symbols.containsKey(name);
            }

            public Component apply(String name) {
                return glyph(name);
            }
        };
        return PaperCanvas.builder(hash, p -> ready.contains(p.getUniqueId()), Key.key("viewel", "journal"), catalog)
            .sprites(sprites)
            .build(this::icon);
    }

    private MeasuredComponent icon(ItemStack item, int height) {
        if (item.getItemMeta() instanceof SkullMeta head && head.getOwningPlayer() != null) {
            var owner = head.getOwningPlayer().getUniqueId();
            if (height >= portraitSize) {
                var face = faces.get(owner);
                if (face == null) return icon("portrait_" + Math.floorMod(owner.hashCode(), 18));
                var rendered = face.getNow(Optional.empty());
                if (rendered.isPresent()) return rendered.get();
            }
            return new PaperCanvas.Icon(Component.object(ObjectContents.playerHead(owner)), 8, 8, 9);
        }
        var name = switch (item.getType()) {
            case PLAYER_HEAD -> "head";
            case DIAMOND_SWORD -> "attack";
            case DIAMOND_CHESTPLATE, LEATHER_HELMET -> "armor";
            case DIAMOND, EMERALD, GOLD_INGOT, QUARTZ -> "gem";
            case AMETHYST_SHARD -> "timer";
            case GRAY_STAINED_GLASS_PANE -> "empty";
            default -> "slot";
        };
        var variant = name + "_" + height;
        return icon(symbols.containsKey(variant) ? variant : name);
    }

    private PaperCanvas.Icon icon(String id) {
        var metrics = catalog.glyphs().get(id);
        return new PaperCanvas.Icon(glyph(id), metrics.width(), metrics.height(), metrics.advance());
    }

    private RasterFont.Rendered mapTile(int size, int step) {
        var marker = Raster.argb(3, 3, new int[]{
            0, -1, 0, -1, 0xffff3333, -1, 0, -1, 0
        });
        int height = size == 24 ? 12 : size;
        int scale = size == 16 ? 2 : 1;
        int[] pixels = new int[size * height];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < size; x++) {
                if (x + y < 4) {
                    continue;
                }
                pixels[y * size + x] = x < size / 2 + y % 3 ? (step % 2 == 0 ? 0xff408855 : 0xff50aa66) : 0xff315988;
            }
        }
        var map = Raster.argb(size, height, pixels).overlay(marker, step % (size - 2), height / 2);
        return rasterFonts.get(scale).render(map);
    }

    void probe(Player p) {
        if (!ready.contains(p.getUniqueId())) {
            p.sendPlainMessage("Pack not ready");
            return;
        }
        var owner = p.getUniqueId();
        var body = new ArrayList<DialogBody>();
        for (int i = 0; i < 2; i++) {
            int index = i;
            var icon = glyph(i == 0 ? "attack" : "armor").hoverEvent(HoverEvent.showText(Component.text("Probe " + i)))
                .clickEvent(ClickEvent.callback(audience -> {
                    if (audience instanceof Player sender && sender.getUniqueId().equals(owner) && ready.contains(sender.getUniqueId())) {
                        plugin.getLogger().info("Glyph probe callback " + index + " " + sender.getName());
                    }
                }));
            var offset = Component.text(BitmapFont.space(i == 0 ? -30 : 30)).font(Key.key("viewel", "journal"));
            body.add(DialogBody.plainMessage(offset.append(icon).append(Component.text(BitmapFont.space(i == 0 ? 30 : -30)).font(Key.key("viewel", "journal"))), 200));
        }
        p.showDialog(Dialog.create(factory -> factory.empty().base(DialogBase.builder(Component.text("Glyph probe")).body(body).build()).type(DialogType.notice())));
    }

    @Override
    public void close() {
        HandlerList.unregisterAll(this);
        faces.clear();
        pendingOpen.clear();
        ready.clear();
        server.stop(0);
    }
}
