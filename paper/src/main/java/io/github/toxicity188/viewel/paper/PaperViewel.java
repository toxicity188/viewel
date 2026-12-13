/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.paper;

import io.github.toxicity188.gaml.Gaml;
import io.github.toxicity188.gaml.reflect.TypeToken;
import io.github.toxicity188.gaml.tree.YamlElement;
import io.github.toxicity188.gaml.tree.YamlMapping;
import io.github.toxicity188.itemel.ItemTemplate;
import io.github.toxicity188.itemel.Itemel;
import io.github.toxicity188.itemel.definition.ItemDefinition;
import io.github.toxicity188.itemel.gaml.ItemelGaml;
import io.github.toxicity188.lexel.ComponentTemplate;
import io.github.toxicity188.lexel.Lexel;
import io.github.toxicity188.lexel.context.Context;
import io.github.toxicity188.lexel.gaml.LexelGaml;
import io.github.toxicity188.viewel.Viewel;
import io.github.toxicity188.viewel.ViewelBuilder;
import io.github.toxicity188.viewel.action.ActionContext;
import io.github.toxicity188.viewel.action.ActionIntent;
import io.github.toxicity188.viewel.action.AnimationAction;
import io.github.toxicity188.viewel.action.CloseAction;
import io.github.toxicity188.viewel.action.ViewAction;
import io.github.toxicity188.viewel.animation.AnimationPlayback;
import io.github.toxicity188.viewel.animation.AnimationTemplate;
import io.github.toxicity188.viewel.animation.FrameAnimations;
import io.github.toxicity188.viewel.definition.ViewBundle;
import io.github.toxicity188.viewel.definition.ViewDefinition;
import io.github.toxicity188.viewel.definition.ViewelGaml;
import io.github.toxicity188.viewel.input.InputProvider;
import io.github.toxicity188.viewel.input.InputValues;
import io.github.toxicity188.viewel.internal.ViewCompiler;
import io.github.toxicity188.viewel.provider.ActionProvider;
import io.github.toxicity188.viewel.provider.ItemProvider;
import io.github.toxicity188.viewel.provider.TextProvider;
import io.github.toxicity188.viewel.provider.ViewCompileContext;
import io.github.toxicity188.viewel.render.Presentation;
import io.github.toxicity188.viewel.render.Renderer;
import io.github.toxicity188.viewel.render.RendererProvider;
import io.github.toxicity188.viewel.session.CloseContext;
import io.github.toxicity188.viewel.session.CloseRegistration;
import io.github.toxicity188.viewel.session.RefreshPolicy;
import io.github.toxicity188.viewel.session.RefreshSafety;
import io.github.toxicity188.viewel.session.SessionDiagnostics;
import io.github.toxicity188.viewel.session.ViewLifecycle;
import io.github.toxicity188.viewel.session.ViewSession;
import io.github.toxicity188.viewel.state.ComputedState;
import io.github.toxicity188.viewel.state.LoadResult;
import io.github.toxicity188.viewel.state.ViewState;
import io.github.toxicity188.viewel.view.ViewContent;
import io.github.toxicity188.viewel.view.ViewTemplate;
import io.papermc.paper.event.entity.EntityEquipmentChangedEvent;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerLocaleChangeEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.NotNullByDefault;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Unmodifiable;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Player-entity-thread Dialog engine. Logical teardown never closes a foreign screen.
 *
 * @since 1.0.0
 */
public final class PaperViewel implements Viewel<Player, ItemStack>, Listener {
    private final Plugin plugin;
    private final Gaml gaml;
    private final Lexel<Player> lexel;
    private final Itemel<Player, ItemStack> itemel;
    private final ComputedState computed;
    private final ViewLifecycle<Player> lifecycle;
    private PaperCanvas canvas;
    private final Map<String, RendererProvider<Player, ItemStack>> rendererProviders;
    private final ThreadLocal<Boolean> notifying = ThreadLocal.withInitial(() -> false);
    private final BiFunction<Player, Context, Context> renderContext;


    private final Map<String, Function<YamlElement, ComponentTemplate<Player>>> texts;
    private final Map<String, Function<YamlElement, ItemTemplate<Player, ItemStack>>> items;
    private final Map<String, Function<YamlElement, ViewAction<Player>>> actions;
    private final Map<String, ViewAction<Player>> callbacks;
    private Map<String, ViewTemplate<Player, ItemStack>> views;
    private final Map<UUID, Session> sessions = new ConcurrentHashMap<>();
    private final PaperContainer.Events containerEvents = new PaperContainer.Events(this);
    private final PlayerScheduler scheduler;
    private final Map<String, AnimationTemplate.Easing> easings;
    private volatile boolean closed;

    private PaperViewel(Builder builder, @Nullable ViewBundle initial) {
        plugin = builder.plugin;
        gaml = builder.gaml;
        scheduler = new PlayerScheduler(plugin);
        lexel = builder.lexel;
        itemel = builder.itemel;
        computed = new ComputedState(builder.computed);
        lifecycle = builder.lifecycle;
        canvas = builder.canvas;
        renderContext = builder.renderContext;
        texts = Map.copyOf(builder.texts);
        items = Map.copyOf(builder.items);
        actions = Map.copyOf(builder.actions);
        callbacks = Map.copyOf(builder.callbacks);
        rendererProviders = Map.copyOf(builder.renderers);
        easings = Map.copyOf(builder.easings);
        compiler = compiler(canvas);
        views = initial == null ? Map.copyOf(builder.views) : compiler.compile(initial, builder.views);
    }

    private static PaperViewel start(Builder builder, @Nullable ViewBundle initial) {
        var engine = new PaperViewel(builder, initial);
        var manager = Bukkit.getPluginManager();
        boolean started = false;
        try {
            manager.registerEvents(engine, engine.plugin);
            manager.registerEvents(engine.containerEvents, engine.plugin);
            started = true;
            return engine;
        } finally {
            if (!started) engine.close();
        }
    }


    /**
     * Creates a builder for a consumer-owned Paper plugin.
     *
     * @param plugin plugin that owns the engine's events and tasks
     * @param lexel  text engine
     * @param itemel item engine sharing the same Lexel instance
     * @return a new builder
     * @throws IllegalArgumentException if Itemel uses another Lexel instance
     * @since 1.0.0
     */
    public static Builder builder(Plugin plugin, Lexel<Player> lexel, Itemel<Player, ItemStack> itemel) {
        return builder(plugin, ViewelGaml.builder().create(), lexel, itemel);
    }

    /**
     * Uses the supplied declaration binder and engines without copying or closing them.
     * Use {@link ViewelGaml#builder()} for the standard Viewel, Lexel and Itemel adapters.
     *
     * @param plugin owner of the engine's events and tasks
     * @param gaml binder configured with declaration adapters
     * @param lexel text engine
     * @param itemel item engine sharing the same Lexel instance
     * @return a new builder
     * @throws IllegalArgumentException if Itemel uses another Lexel instance
     * @since 1.0.0
     */
    public static Builder builder(Plugin plugin, Gaml gaml, Lexel<Player> lexel, Itemel<Player, ItemStack> itemel) {
        return new Builder(plugin, gaml, lexel, itemel);
    }

    /**
     * Collects provider and view registrations for a new Paper engine.
     *
     * @since 1.0.0
     */
    @NotNullByDefault
    public static final class Builder implements ViewelBuilder<Player, ItemStack> {
        private BiFunction<Player, Context, Context> renderContext = (_, state) -> state;

        @Override
        public Builder renderContext(BiFunction<Player, Context, Context> provider) {
            renderContext = Objects.requireNonNull(provider);
            return this;
        }

        private final Map<String, AnimationTemplate.Easing> easings = new HashMap<>();

        @Override
        public Builder easing(String id, AnimationTemplate.Easing easing) {
            register(easings, id, easing);
            return this;
        }

        private @Nullable PaperCanvas canvas;
        private final Map<String, RendererProvider<Player, ItemStack>> renderers = new HashMap<>();

        @Override
        public Builder renderer(String id, RendererProvider<Player, ItemStack> provider) {
            register(renderers, id, provider);
            return this;
        }

        @Override
        public <T> Builder renderer(
            String id,
            Gaml gaml,
            TypeToken<T> type,
            Function<T, Renderer<Player, ItemStack>> provider
        ) {
            var context = new ViewCompileContext<>(gaml, lexel, itemel, id);
            Objects.requireNonNull(provider);
            Objects.requireNonNull(type);
            return renderer(id, settings -> {
                var payload = ((Presentation.Extension<Player>) settings).payload();
                return provider.apply(context.bind(payload, type));
            });
        }

        /**
         * Registers the pack mapping used for Canvas presentation.
         *
         * @param style revision-scoped pack mapping
         * @return this builder
         * @since 1.0.0
         */
        public Builder canvas(PaperCanvas style) {
            canvas = Objects.requireNonNull(style);
            return this;
        }

        private final Plugin plugin;
        private final Gaml gaml;
        private final Lexel<Player> lexel;
        private final Itemel<Player, ItemStack> itemel;
        private final Map<String, ViewTemplate<Player, ItemStack>> views = new HashMap<>();
        private final List<ComputedState.Value<?>> computed = new ArrayList<>();
        private ViewLifecycle<Player> lifecycle = (_, _, _) -> {
        };

        @Override
        public Builder lifecycle(ViewLifecycle<Player> listener) {
            lifecycle = Objects.requireNonNull(listener);
            return this;
        }

        private final Map<String, Function<YamlElement, ComponentTemplate<Player>>> texts = new HashMap<>();
        private final Map<String, Function<YamlElement, ItemTemplate<Player, ItemStack>>> items = new HashMap<>();
        private final Map<String, Function<YamlElement, ViewAction<Player>>> actions = new HashMap<>();
        private final Map<String, ViewAction<Player>> callbacks = new HashMap<>();

        @Override
        public Builder callback(String id, ViewAction<Player> callback) {
            register(callbacks, id, callback);
            return this;
        }

        private static <V> void register(Map<String, V> registry, String id, V value) {
            if (!id.matches("[a-z0-9_.-]+:[a-z0-9_./-]+") || registry.putIfAbsent(id, Objects.requireNonNull(value)) != null) {
                throw new IllegalArgumentException("Invalid or duplicate provider id: " + id);
            }
        }

        @Override
        public Builder textProvider(String id, Function<YamlElement, ComponentTemplate<Player>> provider) {
            register(texts, id, provider);
            return this;
        }

        @Override
        public Builder textProvider(String id, TextProvider<Player, ItemStack> provider) {
            var context = new ViewCompileContext<>(gaml, lexel, itemel, id);
            Objects.requireNonNull(provider);
            return textProvider(id, node -> provider.compile(node, context));
        }

        @Override
        public Builder itemProvider(String id, ItemProvider<Player, ItemStack> provider) {
            var context = new ViewCompileContext<>(gaml, lexel, itemel, id);
            Objects.requireNonNull(provider);
            return itemProvider(id, node -> provider.compile(node, context));
        }

        @Override
        public Builder actionProvider(String id, ActionProvider<Player, ItemStack> provider) {
            var context = new ViewCompileContext<>(gaml, lexel, itemel, id);
            Objects.requireNonNull(provider);
            return actionProvider(id, node -> provider.compile(node, context));
        }

        @Override
        public Builder itemProvider(String id, Function<YamlElement, ItemTemplate<Player, ItemStack>> provider) {
            register(items, id, provider);
            return this;
        }

        @Override
        public Builder actionProvider(String id, Function<YamlElement, ViewAction<Player>> provider) {
            register(actions, id, provider);
            return this;
        }

        @Override
        public Builder computed(ComputedState.Value<?> value) {
            computed.add(Objects.requireNonNull(value));
            return this;
        }

        private Builder(Plugin plugin, Gaml gaml, Lexel<Player> lexel, Itemel<Player, ItemStack> itemel) {
            this.plugin = Objects.requireNonNull(plugin);
            this.gaml = Objects.requireNonNull(gaml);
            this.lexel = Objects.requireNonNull(lexel);
            this.itemel = Objects.requireNonNull(itemel);
            if (itemel.lexel() != lexel) throw new IllegalArgumentException("Itemel must share Lexel");
            items.put("itemel", payload -> itemel.parse(Objects.requireNonNull(gaml.fromYamlTree(payload, ItemDefinition.class))));
        }

        @Override
        public Gaml gaml() {
            return gaml;
        }

        @Override
        public Builder view(String id, ViewTemplate<Player, ItemStack> template) {
            if (views.putIfAbsent(id, Objects.requireNonNull(template)) != null) {
                throw new IllegalArgumentException("Duplicate view: " + id);
            }
            return this;
        }

        @Override
        public PaperViewel create() {
            return start(this, null);
        }

        @Override
        public PaperViewel create(ViewBundle bundle) {
            return start(this, Objects.requireNonNull(bundle));
        }
    }

    private ViewCompiler<Player, ItemStack> compiler;

    private ViewCompiler<Player, ItemStack> compiler(PaperCanvas style) {
        return new ViewCompiler<>(gaml, lexel, texts, actions, items, ItemStack::clone, rendererRegistry(style),
            callbacks, player -> player, easings, computed.animationDependentKeys());
    }

    private Map<String, RendererProvider<Player, ItemStack>> rendererRegistry(PaperCanvas style) {
        var providers = new HashMap<>(rendererProviders);
        providers.put("native", _ -> PaperDialogRenderers.NATIVE);
        providers.put("canvas", settings -> new PaperDialogRenderers.Canvas((Presentation.Canvas<Player>) settings, style));
        providers.put("container", settings -> PaperContainer.compile(this, scheduler, style, (Presentation.Extension<Player>) settings));
        providers.put("anvil", settings -> PaperAnvil.compile(gaml, plugin, scheduler, style, (Presentation.Extension<Player>) settings, this));
        return Map.copyOf(providers);
    }

    @Override
    public @NotNull Gaml gaml() {
        return gaml;
    }

    /**
     * Creates an application binder for nested Paper view, component and item templates.
     * It inherits declaration adapters, retains this engine and compiles inline views on read.
     * Reuse the binder for the lifetime of this engine.
     *
     * @return a new binder with the exact Paper template types registered
     * @since 1.0.0
     */
    public @NotNull Gaml templateGaml() {
        var builder = gaml.newBuilder();
        LexelGaml.registerTemplates(builder, lexel, new TypeToken<>() {});
        ItemelGaml.registerTemplates(builder, itemel, new TypeToken<>() {});
        return ViewelGaml.registerTemplates(builder, this, new TypeToken<>() {}).create();
    }

    @Override
    public @NotNull Lexel<Player> lexel() {
        return lexel;
    }

    @Override
    public @NotNull Itemel<Player, ItemStack> itemel() {
        return itemel;
    }

    @Override
    public synchronized @NotNull ViewTemplate<Player, ItemStack> parse(@NotNull ViewDefinition definition) {
        return compiler.compile(definition);
    }

    @Override
    public synchronized @NotNull @Unmodifiable Map<String, ViewTemplate<Player, ItemStack>> registry() {
        return views;
    }

    @Override
    public synchronized void reload(@NotNull ViewBundle bundle) {
        reload(bundle, canvas);
    }

    /**
     * Atomically publishes definitions and their font mapping. Existing sessions pin both.
     * This method does not present views or interact with player entities.
     *
     * @param bundle         complete candidate bundle
     * @param candidateStyle candidate pack mapping, or null to disable Canvas
     * @throws IllegalStateException    if the engine is closed or this is called from a lifecycle hook
     * @throws IllegalArgumentException if the candidate bundle cannot be compiled
     * @since 1.0.0
     */
    public synchronized void reload(@NotNull ViewBundle bundle, @Nullable PaperCanvas candidateStyle) {
        mutationAllowed();
        if (closed) throw new IllegalStateException("Closed engine");
        var candidateCompiler = compiler(candidateStyle);
        views = candidateCompiler.compile(bundle);
        canvas = candidateStyle;
        compiler = candidateCompiler;
    }

    @Override
    public @NotNull ViewSession<Player> open(@NotNull Player player, @NotNull String id, @NotNull Context context) {
        if (closed) throw new IllegalStateException("Closed engine");
        mutationAllowed();
        var session = newSession(player, context);
        var frame = session.frame(id, Context.empty());
        install(player, session, frame);
        return session;
    }

    @Override
    public @NotNull ViewSession<Player> open(
        @NotNull Player player,
        @NotNull ViewTemplate<Player, ItemStack> view,
        @NotNull Context context
    ) {
        mutationAllowed();
        if (closed) throw new IllegalStateException("Closed engine");
        var session = newSession(player, context);
        var frame = new Frame(view, new ViewState(Context.empty(), session::invalidate), session.ticks, session.providers, session.sessionTracks);
        install(player, session, frame);
        return session;
    }

    private synchronized Session newSession(Player player, Context context) {
        if (closed || !scheduler.owns(player)) throw new IllegalStateException("Expected active engine and player owner thread");
        return new Session(player, context);
    }

    private void install(Player player, Session session, Frame frame) {
        var snapshot = session.evaluate(frame);
        var previous = sessions.get(player.getUniqueId());
        if (previous != null && (previous.presentation.editing() || previous.presentation instanceof Renderer.OwnedHandle)) {
            previous.end(ViewLifecycle.Reason.REPLACE);
        }
        session.send(frame, snapshot);
        session.stack.push(frame);
        Session old;
        synchronized (this) {
            if (closed) {
                session.disposePresentation();
                throw new IllegalStateException("Engine closed during presentation");
            }
            old = sessions.put(player.getUniqueId(), session);
            try {
                session.cancelTask = scheduler.repeat(player, session::updateDirty, session::detach);
            } catch (RuntimeException failure) {
                session.end(ViewLifecycle.Reason.SCHEDULER_RETIRED);
                if (old != null) old.end(ViewLifecycle.Reason.REPLACE);
                throw failure;
            }
        }
        if (old != null) {
            old.end(ViewLifecycle.Reason.REPLACE);
        }
        if (!session.isActive()) throw new IllegalStateException("Session retired during opening");
        session.notifyHook(ViewLifecycle.Event.OPEN, ViewLifecycle.Reason.OPEN);
    }

    @Override
    public @NotNull Optional<ViewSession<Player>> session(@NotNull Player player) {
        return Optional.ofNullable(sessions.get(player.getUniqueId()));
    }

    @Override
    public void invalidate(@NotNull Player player, @NotNull String key) {
        if (!scheduler.owns(player)) throw new IllegalStateException("Expected player owner thread");
        var session = sessions.get(player.getUniqueId());
        if (session != null) {
            var watch = session.stack.element().template.refreshPolicy().watch();
            if (watch.isEmpty() || watch.contains(key)) {
                session.invalidate();
            }
        }
    }

    /**
     * Ends the quitting player's logical session.
     *
     * @param event Paper quit event
     * @since 1.0.0
     */
    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        var session = sessions.get(event.getPlayer().getUniqueId());
        if (session != null) {
            session.end(ViewLifecycle.Reason.QUIT);
        }
    }

    /**
     * Retires the player's session after an uncancelled death.
     *
     * @param event Paper death event
     * @since 1.0.0
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent event) {
        var session = sessions.get(event.getEntity().getUniqueId());
        if (session != null) session.end(ViewLifecycle.Reason.DEATH);
    }

    boolean isStale(Renderer.Request<Player, ItemStack> request) {
        var session = sessions.get(request.player().getUniqueId());
        return session == null || !session.isActive() || !session.id.equals(request.sessionId())
            || session.revision() != request.revision();
    }

    void screenClosed(Renderer.Request<Player, ItemStack> request, InventoryCloseEvent.Reason reason) {
        var session = sessions.get(request.player().getUniqueId());
        if (session == null || session.presenting || !session.id.equals(request.sessionId())
            || session.shownRevision != request.revision()) {
            return;
        }
        session.end(switch (reason) {
            case PLAYER -> ViewLifecycle.Reason.SCREEN_CLOSED;
            case OPEN_NEW -> ViewLifecycle.Reason.SCREEN_REPLACED;
            case DEATH -> ViewLifecycle.Reason.DEATH;
            case DISCONNECT -> ViewLifecycle.Reason.QUIT;
            default -> ViewLifecycle.Reason.SCREEN_LOST;
        });
    }

    /**
     * Invalidates equipment-dependent render values.
     *
     * @param event Paper equipment change event
     * @since 1.0.0
     */
    @EventHandler
    public void onEquipment(EntityEquipmentChangedEvent event) {
        if (event.getEntity() instanceof Player player) {
            invalidate(player, "equipment");
        }
    }

    /**
     * Invalidates locale-dependent render values.
     *
     * @param event Paper locale change event
     * @since 1.0.0
     */
    @EventHandler
    public void onLocale(PlayerLocaleChangeEvent event) {
        invalidate(event.getPlayer(), "locale");
    }

    /**
     * Closes the engine when its owning plugin is disabled.
     *
     * @param event Paper plugin disable event
     * @since 1.0.0
     */
    @EventHandler
    public void onDisable(PluginDisableEvent event) {
        if (event.getPlugin() == plugin) {
            close();
        }
    }

    @Override
    public void close() {
        mutationAllowed();
        synchronized (this) {
            if (closed) return;
            closed = true;
        }
        for (var session : List.copyOf(sessions.values())) {
            if (scheduler.owns(session.entity)) {
                session.end(ViewLifecycle.Reason.ENGINE_CLOSE);
            } else {
                session.end(ViewLifecycle.Reason.ENGINE_CLOSE, false);
                if (plugin.isEnabled()) {
                    try {
                        scheduler.next(session.entity, () -> session.release(ViewLifecycle.Reason.ENGINE_CLOSE));
                    } catch (RejectedExecutionException retired) {
                        // Logical state is detached. A retired owner cannot dispose an inventory.
                        plugin.getLogger().fine("Session owner unavailable during shutdown: " + session.id);
                    }
                }
            }
        }
        HandlerList.unregisterAll(this);
        HandlerList.unregisterAll(containerEvents);
    }

    private void mutationAllowed() {
        if (notifying.get()) throw new IllegalStateException("Expected owner thread outside lifecycle hook");
    }

    private static final class Frame {
        final ViewTemplate<Player, ItemStack> template;
        final Renderer<Player, ItemStack> renderer;
        final FrameAnimations<Player> animations;
        final ViewState locals;
        final Map<String, Object> draft = new HashMap<>();

        Frame(
            ViewTemplate<Player, ItemStack> template,
            ViewState locals,
            long ticks,
            Map<String, RendererProvider<Player, ItemStack>> providers,
            FrameAnimations.SessionTracks<Player> sessionTracks
        ) {
            this.template = template;
            animations = new FrameAnimations<>(template.animations(), ticks, sessionTracks);
            this.locals = locals;
            renderer = template.renderer().orElseGet(() -> {
                var settings = template.presentation();
                var provider = providers.get(settings.renderer());
                if (provider == null) throw new IllegalArgumentException("Unknown renderer: " + settings.renderer());
                return Objects.requireNonNull(provider.compile(settings));
            });
        }
    }

    private final class Session implements ViewSession<Player> {
        final UUID owner;
        final UUID id = UUID.randomUUID();
        final PaperCanvas canvas = PaperViewel.this.canvas;
        final Map<String, RendererProvider<Player, ItemStack>> providers = rendererRegistry(canvas);
        final Map<String, ViewTemplate<Player, ItemStack>> registry = views;
        final Deque<Frame> stack = new ArrayDeque<>();
        final ViewState state;
        final AtomicLong revision = new AtomicLong();
        boolean suspended;
        volatile boolean ended;
        volatile Context committed;
        final Map<Object, Fallback> fallbacks = new LinkedHashMap<>();

        private record Fallback(Consumer<CloseContext> callback, Predicate<Context> presented) {}

        void notifyHook(ViewLifecycle.Event event, ViewLifecycle.Reason reason) {
            notifying.set(true);
            try {
                lifecycle.changed(this, event, reason);
            } catch (RuntimeException failure) {
                plugin.getLogger().warning("Lifecycle hook failed for " + id);
            } finally {
                notifying.remove();
            }
        }

        long lastEvaluation;
        final FrameAnimations.SessionTracks<Player> sessionTracks = new FrameAnimations.SessionTracks<>();
        long animationChanges;
        boolean evaluating;
        long invalidations;
        long renders;
        long sends;
        long shownRevision;
        Renderer.PackCapability shownPack;
        Renderer<Player, ItemStack> shownRenderer;
        Renderer.Handle presentation = Renderer.Handle.NONE;
        boolean presenting;
        long sentAt;
        String lastError;

        @Override
        public @NotNull SessionDiagnostics diagnostics() {
            return new SessionDiagnostics(invalidations, renders, sends, revision(), isActive(), isSuspended(), lastError);
        }

        Runnable cancelTask = () -> {
        };
        long ticks;
        boolean dirty;
        boolean interval;

        private void updateDirty() {
            if (!isActive()) return;
            ticks += 5;
            if (ticks >= 6000) {
                end(ViewLifecycle.Reason.TIMEOUT);
                return;
            }
            if (lostOwnership()) return;
            var done = pending.get();
            if (done != null && done.isDone() && pending.compareAndSet(done, null)) {
                try {
                    done.join().run();
                } catch (RuntimeException failure) {
                    plugin.getLogger().warning("View load failed for " + id);
                }
            }
            if (!isActive() || suspended) return;
            var owned = presentation instanceof Renderer.OwnedHandle handle ? handle : null;
            if (presentation.editing() || owned != null && owned.busy()) return;
            boolean packChanged = owned != null && !pack(entity).equals(shownPack);
            var frame = stack.element();
            if (!(dirty || interval || packChanged || frame.animations.advancing())) return;
            var policy = frame.template.refreshPolicy();
            if (!packChanged && ticks - lastEvaluation < policy.intervalTicks()) return;
            dirty = false;
            try {
                var snapshot = evaluate(frame);
                if (!isActive() || suspended || stack.peek() != frame || !shown.inputs().isEmpty() || !logical.inputs().isEmpty()) return;
                boolean reopen = policy.safety() == RefreshSafety.ALLOW_REOPEN
                    && (frame.renderer == PaperDialogRenderers.NATIVE || frame.renderer instanceof PaperDialogRenderers.Canvas);
                if ((owned != null || reopen)
                    && (packChanged || shownRevision != revision() || !logical.equals(shown) || !sameDisplayContext(snapshot, displayed))) {
                    send(frame, snapshot);
                }
            } catch (RuntimeException failure) {
                lastError = failure.getClass().getName();
                dirty = isActive();
            }
        }

        private boolean lostOwnership() {
            if (!(presentation instanceof Renderer.OwnedHandle owned) || owned.owns()) return false;
            end(ViewLifecycle.Reason.SCREEN_LOST);
            return true;
        }

        long loadGeneration;
        final AtomicReference<CompletableFuture<Runnable>> pending = new AtomicReference<>();
        ViewContent<Player, ItemStack> logical;
        ViewContent<Player, ItemStack> shown;
        Context displayed;

        final Player entity;

        Session(Player player, Context initial) {
            entity = player;
            owner = player.getUniqueId();
            committed = initial;
            state = new ViewState(initial, this::stateChanged);
        }

        private void stateChanged() {
            // Retirement must never iterate the owner's mutable state map.
            committed = state.snapshot();
            invalidate();
        }

        void invalidate() {
            invalidations++;
            if (isActive() && (stack.element().template.refreshPolicy().mode() == RefreshPolicy.Mode.ON_CHANGE
                || stack.element().animations.followsTargets())) {
                dirty = true;
            }
        }

        private void retireLoad() {
            loadGeneration++;
            cancelPending();
        }

        private void cancelPending() {
            var operation = pending.getAndSet(null);
            if (operation != null) {
                operation.cancel(false);
            }
        }

        private void detach() {
            end(closed ? ViewLifecycle.Reason.ENGINE_CLOSE : ViewLifecycle.Reason.SCHEDULER_RETIRED, false);
        }

        private void track(CompletableFuture<Runnable> operation) {
            pending.set(operation);
            if (!isActive()) {
                cancelPending();
            }
        }

        @Override
        public <T> void load(
            @NotNull CompletionStage<T> operation,
            @NotNull Consumer<LoadResult<T>> receive
        ) {
            active();
            Objects.requireNonNull(operation);
            Objects.requireNonNull(receive);
            retireLoad();
            long generation = loadGeneration;
            receive.accept(new LoadResult.Loading<>());
            if (!isActive() || generation != loadGeneration) return;
            track(operation.handle((value, error) -> (Runnable) () -> {
                if (!isActive() || loadGeneration != generation) return;
                if (error != null) {
                    receive.accept(new LoadResult.Error<>(error));
                } else if (value == null) {
                    receive.accept(new LoadResult.Error<>(new NullPointerException("Null load result")));
                } else {
                    receive.accept(new LoadResult.Ready<>(value));
                }
            }).toCompletableFuture());
        }

        Frame frame(String target, Context arguments) {
            var template = registry.get(target);
            if (template == null) throw new IllegalArgumentException("Unknown view: " + target);
            return new Frame(template, new ViewState(arguments, this::invalidate), ticks, providers, sessionTracks);
        }

        private void active() {
            if (!scheduler.owns(entity)) throw new IllegalStateException("Expected player owner thread");
            mutationAllowed();
            if (!isActive() || suspended) throw new IllegalStateException("Inactive or suspended session");
        }

        @Override
        public boolean isSuspended() {
            return suspended && isActive();
        }

        @Override
        public <T> void requestInput(
            @NotNull InputProvider<Player, T> provider,
            @NotNull InputProvider.Request<T> request,
            @NotNull Consumer<InputProvider.Result<T>> receive
        ) {
            active();
            Objects.requireNonNull(receive);
            var ownerPlayer = player();
            revision.incrementAndGet();
            stack.element().animations.suspend(ticks);
            suspended = true;
            disposePresentation();
            notifyHook(ViewLifecycle.Event.SUSPEND, ViewLifecycle.Reason.INPUT);
            retireLoad();
            long generation = loadGeneration;
            try {
                CompletionStage<InputProvider.@Nullable Result<T>> operation = provider.open(ownerPlayer, request);
                if (!isActive() || generation != loadGeneration) return;
                track(operation.handle((var result, @Nullable var error) -> (Runnable) () -> {
                    if (!isActive() || generation != loadGeneration) return;
                    stack.element().animations.resume(ticks);
                    suspended = false;
                    notifyHook(ViewLifecycle.Event.RESUME, ViewLifecycle.Reason.INPUT);
                    if (error != null) {
                        receive.accept(new InputProvider.Result.Failure<>(error));
                    } else if (result == null || result instanceof InputProvider.Result.Success<T>(var value) && !request.type().isInstance(value)) {
                        receive.accept(new InputProvider.Result.Failure<>(new IllegalArgumentException("Invalid input result")));
                    } else {
                        receive.accept(result);
                    }
                }).toCompletableFuture());
            } catch (RuntimeException error) {
                if (!isActive() || generation != loadGeneration) return;
                stack.element().animations.resume(ticks);
                suspended = false;
                notifyHook(ViewLifecycle.Event.RESUME, ViewLifecycle.Reason.INPUT);
                receive.accept(new InputProvider.Result.Failure<>(error));
            }
        }

        @Override
        public @NotNull UUID id() {
            return id;
        }

        @Override
        public @NotNull Player player() {
            active();
            return entity;
        }

        @Override
        public long revision() {
            return revision.get();
        }

        @Override
        public @NotNull Optional<AnimationPlayback.Sample<?>> animation(@NotNull String id) {
            long tick = frameTicks();
            var frame = stack.element();
            enterEvaluation();
            try {
                return frame.animations.sample(id, entity, inputContext(frame, tick), ticks);
            } finally {
                evaluating = false;
            }
        }

        @Override
        public void animation(@NotNull String id, @NotNull AnimationPlayback.Operation operation, long target) {
            active();
            if (evaluating) throw new IllegalStateException("Playback control during render");
            if (stack.element().animations.control(id, operation, ticks, target)) {
                dirty = true;
                animationChanges++;
            }
        }

        @Override
        public long frameTicks() {
            active();
            var frame = stack.element();
            return frame.animations.frameTicks(ticks);
        }

        @Override
        public boolean isActive() {
            return !ended && !closed && sessions.get(owner) == this;
        }

        @Override
        public @NotNull ViewState state() {
            return state;
        }

        @Override
        public @NotNull ViewState locals() {
            active();
            return stack.element().locals;
        }

        @Override
        public @NotNull @Unmodifiable Map<String, Object> inputs() {
            active();
            return Map.copyOf(stack.element().draft);
        }

        @Override
        public void push(@NotNull String id, @NotNull Context arguments) {
            active();
            if (stack.size() >= 32) throw new IllegalStateException("Navigation depth exceeds 32");
            var next = frame(id, arguments);
            present(next);
            retireLoad();
            stack.element().animations.suspend(ticks);
            stack.push(next);
            notifyHook(ViewLifecycle.Event.SUSPEND, ViewLifecycle.Reason.PUSH);
            notifyHook(ViewLifecycle.Event.OPEN, ViewLifecycle.Reason.PUSH);
        }

        @Override
        public void replace(@NotNull String id, @NotNull Context arguments) {
            active();
            var next = frame(id, arguments);
            present(next);
            retireLoad();
            stack.pop();
            stack.push(next);
            notifyHook(ViewLifecycle.Event.CLOSE, ViewLifecycle.Reason.REPLACE);
            notifyHook(ViewLifecycle.Event.OPEN, ViewLifecycle.Reason.REPLACE);
        }

        @Override
        public void back() {
            active();
            var frames = stack.iterator();
            frames.next();
            if (frames.hasNext()) {
                var parent = frames.next();
                present(parent);
                parent.animations.resume(ticks);
                retireLoad();
                stack.pop();
                notifyHook(ViewLifecycle.Event.CLOSE, ViewLifecycle.Reason.BACK);
                notifyHook(ViewLifecycle.Event.RESUME, ViewLifecycle.Reason.BACK);
            }
        }

        @Override
        public void refresh() {
            active();
            var frame = stack.element();
            var owned = presentation instanceof Renderer.OwnedHandle handle ? handle : null;
            if (owned != null) {
                if (lostOwnership()) return;
                if (owned.busy()) {
                    dirty = true;
                    return;
                }
            }
            dirty = false;
            var snapshot = evaluate(frame);
            if (presentation.editing()) return;
            if (frame.renderer instanceof PaperDialogRenderers.Canvas && shownRevision == revision() && !shown.inputs().isEmpty()) return;
            boolean changedHeader = owned != null && (!pack(entity).equals(shownPack) || !logical.title().equals(shown.title()));
            if (!changedHeader && shownRenderer == renderer(frame, player(), logical) && shownRevision == revision()) {
                if (logical.equals(shown) && sameDisplayContext(snapshot, displayed)) return;
                if (ticks - sentAt < frame.template.refreshPolicy().intervalTicks()) {
                    dirty = owned != null || frame.template.refreshPolicy().safety() == RefreshSafety.ALLOW_REOPEN;
                    return;
                }
            }
            send(frame, snapshot);
        }

        private boolean sameDisplayContext(Context next, Context previous) {
            // A skipped send retains the clock sample of the displayed revision.
            return next.toBuilder().remove("animation.elapsed").build().values()
                .equals(previous.toBuilder().remove("animation.elapsed").build().values());
        }

        @Override
        public @NotNull CloseRegistration onClose(@NotNull Consumer<CloseContext> callback, @NotNull Predicate<Context> presented) {
            active();
            var key = new Object();
            var registrations = fallbacks;
            synchronized (registrations) {
                if (ended) throw new IllegalStateException("Session ended");
                registrations.put(key, new Fallback(Objects.requireNonNull(callback), Objects.requireNonNull(presented)));
            }
            return () -> {
                synchronized (registrations) {
                    registrations.remove(key);
                }
            };
        }

        private void acknowledge(Context snapshot) {
            Map<Object, Fallback> pending;
            synchronized (fallbacks) {
                if (fallbacks.isEmpty()) return;
                pending = Map.copyOf(fallbacks);
            }
            notifying.set(true);
            try {
                pending.forEach((key, fallback) -> {
                    try {
                        if (fallback.presented.test(snapshot)) {
                            synchronized (fallbacks) {
                                fallbacks.remove(key);
                            }
                        }
                    } catch (RuntimeException failure) {
                        plugin.getLogger().warning("Presentation predicate failed for " + id);
                    }
                });
            } finally {
                notifying.remove();
            }
        }

        @Override
        public void close() {
            if (ended) return;
            mutationAllowed();
            if (!scheduler.owns(entity)) throw new IllegalStateException("Expected player owner thread");
            end(ViewLifecycle.Reason.EXPLICIT);
        }

        void end(ViewLifecycle.Reason reason) {
            end(reason, true);
        }

        private void end(ViewLifecycle.Reason reason, boolean ownerThread) {
            List<Fallback> callbacks;
            CloseContext context;
            synchronized (fallbacks) {
                if (ended) return;
                ended = true;
                revision.incrementAndGet();
                sessions.remove(owner, this);
                context = new CloseContext(id, reason, committed);
                callbacks = List.copyOf(fallbacks.values());
                fallbacks.clear();
            }
            if (reason != ViewLifecycle.Reason.SCHEDULER_RETIRED) {
                try {
                    cancelTask.run();
                } catch (RuntimeException failure) {
                    plugin.getLogger().warning("Task cancellation failed for " + id);
                }
            }
            cancelPending();
            notifying.set(true);
            try {
                for (var fallback : callbacks) {
                    try {
                        fallback.callback.accept(context);
                    } catch (RuntimeException failure) {
                        plugin.getLogger().warning("Close callback failed for " + id + ": " + failure);
                    }
                }
            } finally {
                notifying.remove();
                if (ownerThread) release(reason);
            }
        }

        private void release(ViewLifecycle.Reason reason) {
            disposePresentation();
            interval = false;
            dirty = false;
            stack.clear();
            sessionTracks.clear();
            shown = null;
            displayed = null;
            logical = null;
            notifyHook(ViewLifecycle.Event.CLOSE, reason);
        }

        private Context inputContext(Frame frame, long tick) {
            var builder = state.snapshot().toBuilder();
            frame.locals.snapshot().values().forEach(builder::put);
            var host = renderContext.apply(entity, builder.put("animation.elapsed", tick).build());
            for (var key : host.values().keySet()) {
                if (key.startsWith("animation.") && !key.equals("animation.elapsed") || computed.animationDependentKeys().contains(key)) {
                    throw new IllegalArgumentException("Reserved render context key: " + key);
                }
            }
            return computed.beforeAnimations(host);
        }

        private void enterEvaluation() {
            if (evaluating) throw new IllegalStateException("Recursive animation or render dependency");
            evaluating = true;
        }

        private Context evaluate(Frame frame) {
            enterEvaluation();
            try {
                var snapshot = sampleContext(frame);
                logical = frame.template.renderSampled(entity, snapshot);
                renders++;
                lastEvaluation = ticks;
                return snapshot;
            } finally {
                evaluating = false;
            }
        }

        private Context sampleContext(Frame frame) {
            long tick = frame.animations.frameTicks(ticks);
            return computed.afterAnimations(frame.animations.evaluate(entity, inputContext(frame, tick), ticks));
        }

        private boolean enabled(Frame frame, Predicate<Context> guard) {
            enterEvaluation();
            boolean advancing = frame.animations.advancing();
            try {
                return guard.test(sampleContext(frame));
            } finally {
                if (advancing && !frame.animations.advancing()) dirty = true;
                evaluating = false;
            }
        }

        private void present(Frame frame) {
            if (lostOwnership()) throw new IllegalStateException("Screen ownership lost");
            var snapshot = evaluate(frame);
            send(frame, snapshot);
            if (!isActive()) throw new IllegalStateException("Session ended during navigation");
        }

        private void send(Frame frame, Context snapshot) {
            if (ended || closed || !stack.isEmpty() && !isActive()) return;
            var player = entity;
            var content = logical;
            var renderer = renderer(frame, player, content);
            long previous = revision();
            long next = previous + 1;
            var request = new Renderer.Request<>(player, id, next, snapshot, content, frame.draft, pack(player),
                (actor, index, fields, guard) -> dispatch(frame, next, index, actor, fields, guard, renderer));
            presenting = true;
            boolean replacing = false;
            try {
                boolean updated = false;
                if (stack.peek() == frame && renderer == shownRenderer && presentation instanceof Renderer.OwnedHandle owned) {
                    if (lostOwnership() || owned.busy()) return;
                    updated = renderer.update(owned, request);
                    if (lostOwnership()) return;
                }
                if (!updated) {
                    replacing = true;
                    disposePresentation();
                    if (ended || closed) return;
                    presentation = Objects.requireNonNull(renderer.present(request), "Missing renderer handle");
                    if (ended || closed) {
                        disposePresentation();
                        return;
                    }
                }
            } catch (RuntimeException failure) {
                if (replacing) {
                    end(ViewLifecycle.Reason.SEND_FAILURE);
                }
                throw failure;
            } finally {
                presenting = false;
            }
            if (!revision.compareAndSet(previous, next)) return;
            shownRevision = next;
            shownRenderer = renderer;
            shownPack = request.pack();
            sentAt = ticks;
            sends++;
            interval = frame.template.refreshPolicy().mode() == RefreshPolicy.Mode.INTERVAL;
            shown = content;
            displayed = snapshot;
            dirty = false;
            acknowledge(snapshot);
        }

        private Renderer<Player, ItemStack> renderer(Frame frame, Player player, ViewContent<Player, ItemStack> content) {
            var renderer = frame.renderer;
            return renderer.available(player, content) ? renderer : PaperDialogRenderers.NATIVE;
        }

        private Renderer.PackCapability pack(Player player) {
            return canvas == null ? new Renderer.PackCapability(null, false)
                : new Renderer.PackCapability(canvas.revision(), canvas.applied().test(player));
        }

        private void disposePresentation() {
            var current = presentation;
            presentation = Renderer.Handle.NONE;
            try {
                current.dispose();
            } catch (RuntimeException failure) {
                plugin.getLogger().warning("Renderer disposal failed in session " + id);
            }
        }

        private void dispatch(
            @NotNull Frame frame,
            long next,
            int index,
            Player sender,
            Map<String, ?> fields,
            Predicate<Context> guard,
            Renderer<Player, ItemStack> renderer
        ) {
            if (sender == null || !scheduler.owns(sender) || presenting || !sender.getUniqueId().equals(owner) || !isActive() || suspended || revision() != next
                || stack.peek() != frame || index < 0 || index >= shown.buttons().size()) {
                return;
            }
            if (presentation instanceof Renderer.OwnedHandle) {
                if (lostOwnership()) return;
                if (!pack(sender).equals(shownPack)) {
                    refresh();
                    return;
                }
            }
            var button = shown.buttons().get(index);
            if (!renderer.available(sender, shown)) return;
            if (guard != null && !enabled(frame, guard)) return;
            boolean playbackControl = !button.readsInputs() && button.action() instanceof AnimationAction<?>;
            boolean accepted = playbackControl ? revision() == next : revision.compareAndSet(next, next + 1);
            if (!accepted) return;
            var submission = new HashMap<String, Object>();
            if (button.readsInputs()) {
                for (var input : shown.inputs()) {
                    var value = fields.get(input.id());
                    if (!input.accepts(value)) {
                        sender.sendPlainMessage("Please enter a valid value.");
                        refresh();
                        return;
                    }
                    submission.put(input.id(), value);
                }
            }
            frame.draft.putAll(submission);
            long beforeAnimation = animationChanges;
            try {
                boolean retainedCanvas = renderer instanceof PaperDialogRenderers.Canvas && shown.inputs().isEmpty() && shown.layout().escape();
                if (retainedCanvas && button.action() instanceof CloseAction<?>) {
                    sender.closeDialog();
                }
                button.action().execute(new ActionContext<>(sender, this, displayed, new InputValues(submission),
                    new YamlMapping()));
                if (playbackControl) {
                    // A no-op playback command can leave an input-free Canvas and its other buttons active.
                    if (beforeAnimation != animationChanges || renderer == PaperDialogRenderers.NATIVE
                        || renderer instanceof PaperDialogRenderers.Canvas && !retainedCanvas) {
                        if (revision.compareAndSet(next, next + 1)) refresh();
                    }
                    return;
                }
            } catch (RuntimeException failure) {
                lastError = failure.getClass().getName();
                plugin.getLogger().warning("Dialog action failed in session " + id);
                sender.sendPlainMessage("Dialog action failed.");
                close();
                return;
            }
            if (isActive() && !suspended && revision() == next + 1
                && (beforeAnimation != animationChanges
                    || presentation instanceof Renderer.OwnedHandle owned && owned.refreshAfterAction()
                || frame.template.refreshPolicy().mode() == RefreshPolicy.Mode.ON_ACTION)) {
                refresh();
            }
        }
    }

    static int buttonWithIntent(ViewContent<Player, ItemStack> content, ActionIntent intent) {
        int found = -1;
        for (int index = 0; index < content.buttons().size(); index++) {
            if (content.buttons().get(index).intent() != intent) {
                continue;
            }
            if (found >= 0) return -1;
            found = index;
        }
        return found;
    }
}
