package io.github.toxicity188.viewel.paper;

import io.github.toxicity188.gaml.Gaml;
import io.github.toxicity188.gaml.GamlBuilder;
import io.github.toxicity188.gaml.reflect.TypeToken;
import io.github.toxicity188.gaml.tree.YamlElement;
import io.github.toxicity188.gaml.tree.YamlMapping;
import io.github.toxicity188.itemel.ItemDefinition;
import io.github.toxicity188.itemel.ItemTemplate;
import io.github.toxicity188.itemel.Itemel;
import io.github.toxicity188.itemel.ItemelGaml;
import io.github.toxicity188.lexel.ComponentTemplate;
import io.github.toxicity188.lexel.Lexel;
import io.github.toxicity188.lexel.context.Context;
import io.github.toxicity188.viewel.Viewel;
import io.github.toxicity188.viewel.action.ActionContext;
import io.github.toxicity188.viewel.action.ActionIntent;
import io.github.toxicity188.viewel.action.ViewAction;
import io.github.toxicity188.viewel.definition.ViewBundle;
import io.github.toxicity188.viewel.definition.ViewDefinition;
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
import io.github.toxicity188.viewel.session.RefreshPolicy;
import io.github.toxicity188.viewel.session.SessionDiagnostics;
import io.github.toxicity188.viewel.session.ViewLifecycle;
import io.github.toxicity188.viewel.session.ViewSession;
import io.github.toxicity188.viewel.state.ComputedState;
import io.github.toxicity188.viewel.state.LoadResult;
import io.github.toxicity188.viewel.state.ViewState;
import io.github.toxicity188.viewel.view.ViewContent;
import io.github.toxicity188.viewel.view.ViewTemplate;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Main-thread native Dialog engine. Logical teardown never closes a foreign screen.
 *
 * @since 1.0.0
 */
public final class PaperViewel implements Viewel<Player, ItemStack>, Listener {
    private final Plugin plugin;
    private final Lexel<Player> lexel;
    private final Itemel<Player, ItemStack> itemel;
    private final ComputedState computed;
    private final ViewLifecycle<Player> lifecycle;
    private PaperCanvas canvas;
    private final Map<String, RendererProvider<Player, ItemStack>> rendererProviders;
    private boolean notifying;
    private final Map<String, TextEditor> editors;
    private final BiFunction<Player, Context, Context> renderContext;

    /**
     * Platform editor for a validated single-field form. Return Cancel on a user close.
     *
     * @since 1.0.0
     */
    @FunctionalInterface
    public interface TextEditor {
        /**
         * Opens the temporary editor on the Paper thread.
         *
         * @param player editing player
         * @param input  validated form definition and initial text
         * @return a stage completing with success, cancellation or failure
         * @since 1.0.0
         */
        CompletionStage<InputProvider.Result<String>> open(Player player, ViewContent.TextInput input);
    }

    private final Map<String, Function<YamlElement, ComponentTemplate<Player>>> texts;
    private final Map<String, Function<YamlElement, ItemTemplate<Player, ItemStack>>> items;
    private final Map<String, Function<YamlElement, ViewAction<Player>>> actions;
    private final Map<String, ViewAction<Player>> callbacks;
    private Map<String, ViewTemplate<Player, ItemStack>> views;
    private final Map<UUID, Session> sessions = new HashMap<>();
    private final Set<Session> dirtySessions = new LinkedHashSet<>();
    private final Set<Session> loadingSessions = new LinkedHashSet<>();
    private final Set<Session> intervalSessions = new LinkedHashSet<>();
    private long ticks;
    private final BukkitTask updateTask;
    private boolean closed;

    private PaperViewel(Builder builder) {
        plugin = builder.plugin;
        lexel = builder.lexel;
        itemel = builder.itemel;
        computed = new ComputedState(builder.computed);
        lifecycle = builder.lifecycle;
        canvas = builder.canvas;
        editors = Map.copyOf(builder.editors);
        renderContext = builder.renderContext;
        texts = Map.copyOf(builder.texts);
        items = Map.copyOf(builder.items);
        actions = Map.copyOf(builder.actions);
        callbacks = Map.copyOf(builder.callbacks);
        rendererProviders = Map.copyOf(builder.renderers);
        compiler = compiler(canvas);
        views = Map.copyOf(builder.views);
        Bukkit.getPluginManager().registerEvents(this, plugin);
        updateTask = Bukkit.getScheduler().runTaskTimer(plugin, this::updateDirty, 5, 5);
    }

    private void updateDirty() {
        ticks += 5;
        dirtySessions.addAll(intervalSessions);
        for (var session : List.copyOf(loadingSessions)) {
            var pending = session.pending;
            if (pending != null && !pending.isDone()) continue;
            loadingSessions.remove(session);
            session.pending = null;
            if (pending != null) {
                try {
                    pending.join().run();
                } catch (RuntimeException failure) {
                    plugin.getLogger().warning("View load failed for " + session.id());
                }
            }
        }
        for (var session : List.copyOf(dirtySessions)) {
            if (!session.isActive()) continue;
            if (ticks - session.lastEvaluation < session.stack.element().template.refreshPolicy().intervalTicks()) continue;
            dirtySessions.remove(session);
            try {
                session.evaluate(session.stack.element());
            } catch (RuntimeException failure) {
                session.lastError = failure.getClass().getName();
                plugin.getLogger().warning("View evaluation failed for " + session.id());
            }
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
        return new Builder(plugin, lexel, itemel);
    }

    /**
     * Collects provider and view registrations for a new Paper engine.
     *
     * @since 1.0.0
     */
    public static final class Builder {
        private final Map<String, TextEditor> editors = new HashMap<>();
        private BiFunction<Player, Context, Context> renderContext = (player, state) -> state;

        /**
         * Samples host-owned values once per logical render on the Paper thread, before computed values.
         *
         * @param provider sampler that adds or replaces render-context values
         * @return this builder
         * @since 1.0.0
         */
        public Builder renderContext(BiFunction<Player, Context, Context> provider) {
            renderContext = Objects.requireNonNull(provider);
            return this;
        }

        /**
         * Opts a single text field into an external editor for a two-button submit/cancel form.
         *
         * @param inputId text field ID opted into external editing
         * @param editor  external editor for this field
         * @return this builder
         * @throws IllegalArgumentException if an editor is already registered for the field
         * @since 1.0.0
         */
        public Builder textEditor(String inputId, TextEditor editor) {
            if (editors.putIfAbsent(inputId, Objects.requireNonNull(editor)) != null) throw new IllegalArgumentException("Duplicate editor: " + inputId);
            return this;
        }

        private PaperCanvas canvas;
        private final Map<String, RendererProvider<Player, ItemStack>> renderers = new HashMap<>();

        /**
         * Registers a renderer provider under a unique extension ID.
         *
         * @param id       stable namespaced renderer ID
         * @param provider compiler of renderer configuration
         * @return this builder
         * @throws IllegalArgumentException if the renderer ID is reserved, invalid or already registered
         * @since 1.0.0
         */
        public Builder renderer(String id, RendererProvider<Player, ItemStack> provider) {
            if (id.equals("native") || id.equals("canvas")) throw new IllegalArgumentException("Reserved renderer: " + id);
            register(renderers, id, provider);
            return this;
        }

        /**
         * Registers a renderer that compiles a typed configuration.
         *
         * @param id       stable namespaced renderer ID
         * @param gaml     binder for the extension's configuration
         * @param type     expected configuration type
         * @param provider compiles a reusable renderer from the configuration
         * @param <T>      configuration type
         * @return this builder
         * @throws IllegalArgumentException if the renderer ID is reserved, invalid or already registered
         * @since 1.0.0
         */
        public <T> Builder renderer(String id, Gaml gaml, TypeToken<T> type,
                                    Function<T, Renderer<Player, ItemStack>> provider) {
            var context = new ViewCompileContext<>(lexel, itemel, id);
            return renderer(id, settings -> {
                var payload = ((Presentation.Extension<Player>) settings).payload();
                return provider.apply(context.bind(gaml, payload, type));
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
        private final Lexel<Player> lexel;
        private final Itemel<Player, ItemStack> itemel;
        private final Map<String, ViewTemplate<Player, ItemStack>> views = new HashMap<>();
        private final List<ComputedState.Value<?>> computed = new ArrayList<>();
        private ViewLifecycle<Player> lifecycle = (session, event, reason) -> {
        };

        /**
         * Sets the callback for logical session transitions.
         *
         * @param listener owner-thread listener
         * @return this builder
         * @since 1.0.0
         */
        public Builder lifecycle(ViewLifecycle<Player> listener) {
            lifecycle = Objects.requireNonNull(listener);
            return this;
        }

        private final Map<String, Function<YamlElement, ComponentTemplate<Player>>> texts = new HashMap<>();
        private final Map<String, Function<YamlElement, ItemTemplate<Player, ItemStack>>> items = new HashMap<>();
        private final Map<String, Function<YamlElement, ViewAction<Player>>> actions = new HashMap<>();
        private final Map<String, ViewAction<Player>> callbacks = new HashMap<>();

        /**
         * Registers a named action used by YAML callback declarations.
         *
         * @param id       unique namespaced callback ID
         * @param callback compiled owner-thread action
         * @return this builder
         * @throws IllegalArgumentException if the ID is invalid or already registered
         * @since 1.0.0
         */
        public Builder callback(String id, ViewAction<Player> callback) {
            register(callbacks, id, callback);
            return this;
        }

        private static <V> void register(Map<String, V> registry, String id, V value) {
            if (!id.matches("[a-z0-9_.-]+:[a-z0-9_./-]+") || registry.putIfAbsent(id, Objects.requireNonNull(value)) != null) {
                throw new IllegalArgumentException("Invalid or duplicate provider id: " + id);
            }
        }

        /**
         * Registers a compiler for extension text declarations.
         *
         * @param id       unique namespaced text provider ID
         * @param provider provider invoked on a detached payload during compilation
         * @return this builder
         * @throws IllegalArgumentException if the ID is invalid or already registered
         * @since 1.0.0
         */
        public Builder textProvider(String id, Function<YamlElement, ComponentTemplate<Player>> provider) {
            register(texts, id, provider);
            return this;
        }

        /**
         * Registers a compiler for extension text declarations.
         *
         * @param id       unique namespaced text provider ID
         * @param provider provider invoked on a detached payload during compilation
         * @return this builder
         * @throws IllegalArgumentException if the ID is invalid or already registered
         * @since 1.0.0
         */
        public Builder textProvider(String id, TextProvider<Player, ItemStack> provider) {
            var context = new ViewCompileContext<>(lexel, itemel, id);
            return textProvider(id, node -> provider.compile(node, context));
        }

        /**
         * Registers a compiler for extension item declarations.
         *
         * @param id       unique namespaced item provider ID
         * @param provider provider invoked on a detached payload during compilation
         * @return this builder
         * @throws IllegalArgumentException if the ID is invalid or already registered
         * @since 1.0.0
         */
        public Builder itemProvider(String id, ItemProvider<Player, ItemStack> provider) {
            var context = new ViewCompileContext<>(lexel, itemel, id);
            return itemProvider(id, node -> provider.compile(node, context));
        }

        /**
         * Registers a compiler for extension action declarations.
         *
         * @param id       unique namespaced action provider ID
         * @param provider provider invoked on a detached payload during compilation
         * @return this builder
         * @throws IllegalArgumentException if the ID is invalid or already registered
         * @since 1.0.0
         */
        public Builder actionProvider(String id, ActionProvider<Player, ItemStack> provider) {
            var context = new ViewCompileContext<>(lexel, itemel, id);
            return actionProvider(id, node -> provider.compile(node, context));
        }

        /**
         * Registers a compiler for extension item declarations.
         *
         * @param id       unique namespaced item provider ID
         * @param provider provider invoked on a detached payload during compilation
         * @return this builder
         * @throws IllegalArgumentException if the ID is invalid or already registered
         * @since 1.0.0
         */
        public Builder itemProvider(String id, Function<YamlElement, ItemTemplate<Player, ItemStack>> provider) {
            register(items, id, provider);
            return this;
        }

        /**
         * Registers a compiler for extension action declarations.
         *
         * @param id       unique namespaced action provider ID
         * @param provider provider invoked on a detached payload during compilation
         * @return this builder
         * @throws IllegalArgumentException if the ID is invalid or already registered
         * @since 1.0.0
         */
        public Builder actionProvider(String id, Function<YamlElement, ViewAction<Player>> provider) {
            register(actions, id, provider);
            return this;
        }

        /**
         * Adds a computed render-context entry.
         *
         * @param value computation and declared dependencies
         * @return this builder
         * @since 1.0.0
         */
        public Builder computed(ComputedState.Value<?> value) {
            computed.add(Objects.requireNonNull(value));
            return this;
        }

        private Builder(Plugin plugin, Lexel<Player> lexel, Itemel<Player, ItemStack> itemel) {
            this.plugin = Objects.requireNonNull(plugin);
            this.lexel = Objects.requireNonNull(lexel);
            this.itemel = Objects.requireNonNull(itemel);
            if (itemel.lexel() != lexel) throw new IllegalArgumentException("Itemel must share Lexel");
            var binder = ItemelGaml.registerDefinitions(new GamlBuilder()).create();
            items.put("itemel", payload -> itemel.parse(Objects.requireNonNull(binder.fromYamlTree(payload,
                ItemDefinition.class))));
        }

        /**
         * Registers a compiled template in the initial registry.
         *
         * @param id       view ID
         * @param template reusable view template
         * @return this builder
         * @throws IllegalArgumentException if the ID is already registered
         * @since 1.0.0
         */
        public Builder view(String id, ViewTemplate<Player, ItemStack> template) {
            if (views.putIfAbsent(id, Objects.requireNonNull(template)) != null) {
                throw new IllegalArgumentException("Duplicate view: " + id);
            }
            return this;
        }

        /**
         * Creates the engine and registers its Paper listener and scheduler. Call on the server main thread.
         *
         * @return the engine owned by the caller
         * @since 1.0.0
         */
        public PaperViewel create() {
            return new PaperViewel(this);
        }
    }

    private ViewCompiler<Player, ItemStack> compiler;

    private ViewCompiler<Player, ItemStack> compiler(PaperCanvas style) {
        return new ViewCompiler<>(lexel, texts, actions, items, ItemStack::clone, rendererRegistry(style), callbacks, player -> player);
    }

    private Map<String, RendererProvider<Player, ItemStack>> rendererRegistry(PaperCanvas style) {
        var providers = new HashMap<>(rendererProviders);
        providers.put("native", settings -> PaperDialogRenderers.NATIVE);
        providers.put("canvas", settings -> new PaperDialogRenderers.Canvas((Presentation.Canvas<Player>) settings, style));
        return Map.copyOf(providers);
    }

    @Override
    public Lexel<Player> lexel() {
        return lexel;
    }

    @Override
    public Itemel<Player, ItemStack> itemel() {
        return itemel;
    }

    @Override
    public ViewTemplate<Player, ItemStack> parse(ViewDefinition definition) {
        return compiler.compile(definition);
    }

    @Override
    public Map<String, ViewTemplate<Player, ItemStack>> registry() {
        return views;
    }

    @Override
    public void reload(ViewBundle bundle) {
        reload(bundle, canvas);
    }

    /**
     * Publishes definitions and their font mapping together on the server thread. Existing sessions pin both.
     *
     * @param bundle         complete candidate bundle
     * @param candidateStyle candidate pack mapping, or null to disable Canvas
     * @since 1.0.0
     */
    public void reload(ViewBundle bundle, PaperCanvas candidateStyle) {
        mutationAllowed();
        if (closed) throw new IllegalStateException("Closed engine");
        var candidateCompiler = compiler(candidateStyle);
        var candidate = candidateCompiler.compile(bundle);
        views = candidate;
        canvas = candidateStyle;
        compiler = candidateCompiler;
    }

    @Override
    public ViewSession<Player> open(Player player, String id, Context context) {
        if (closed) throw new IllegalStateException("Closed engine");
        mutationAllowed();
        var session = new Session(player.getUniqueId(), context);
        var frame = session.frame(id, Context.empty());
        return install(player, session, frame);
    }

    @Override
    public ViewSession<Player> open(Player player, ViewTemplate<Player, ItemStack> view, Context context) {
        mutationAllowed();
        if (closed) throw new IllegalStateException("Closed engine");
        var session = new Session(player.getUniqueId(), context);
        var frame = new Frame(view, new ViewState(Context.empty(), session::invalidate), ticks, session.providers);
        return install(player, session, frame);
    }

    private Session install(Player player, Session session, Frame frame) {
        session.present(frame);
        session.stack.push(frame);
        var old = sessions.put(player.getUniqueId(), session);
        if (old != null) {
            old.end(ViewLifecycle.Reason.REPLACE);
        }
        session.timeout = Bukkit.getScheduler().runTaskLater(plugin, () -> session.end(ViewLifecycle.Reason.TIMEOUT), 20L * 60 * 5);
        session.notifyHook(ViewLifecycle.Event.OPEN, ViewLifecycle.Reason.OPEN);
        return session;
    }

    @Override
    public Optional<ViewSession<Player>> session(Player player) {
        return Optional.ofNullable(sessions.get(player.getUniqueId()));
    }

    @Override
    public void invalidate(Player player, String key) {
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
     * Invalidates equipment-dependent render values.
     *
     * @param event Paper equipment change event
     * @since 1.0.0
     */
    @EventHandler
    public void onEquipment(io.papermc.paper.event.entity.EntityEquipmentChangedEvent event) {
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
    public void onLocale(org.bukkit.event.player.PlayerLocaleChangeEvent event) {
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
        if (closed) return;
        mutationAllowed();
        closed = true;
        updateTask.cancel();
        List.copyOf(sessions.values()).forEach(s -> s.end(ViewLifecycle.Reason.ENGINE_CLOSE));
        HandlerList.unregisterAll(this);
    }

    private void mutationAllowed() {
        if (!Bukkit.isPrimaryThread() || notifying) throw new IllegalStateException("Expected owner thread outside lifecycle hook");
    }

    private static final class Frame {
        final ViewTemplate<Player, ItemStack> template;
        final Renderer<Player, ItemStack> renderer;
        final ViewState locals;
        final Map<String, Object> draft = new HashMap<>();
        boolean nativeEditor;
        long elapsed;
        long resumed;

        Frame(ViewTemplate<Player, ItemStack> template, ViewState locals, long ticks,
              Map<String, RendererProvider<Player, ItemStack>> providers) {
            this.template = template;
            this.locals = locals;
            resumed = ticks;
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
        long revision;
        boolean suspended;
        boolean ended;

        void notifyHook(ViewLifecycle.Event event, ViewLifecycle.Reason reason) {
            notifying = true;
            try {
                lifecycle.changed(this, event, reason);
            } catch (RuntimeException failure) {
                plugin.getLogger().warning("Lifecycle hook failed for " + id);
            } finally {
                notifying = false;
            }
        }

        long lastEvaluation;
        long invalidations;
        long renders;
        long sends;
        long shownRevision;
        Renderer<Player, ItemStack> shownRenderer;
        Renderer.Handle presentation = Renderer.Handle.NONE;
        boolean presenting;
        long sentAt;
        String lastError;

        @Override
        public SessionDiagnostics diagnostics() {
            return new SessionDiagnostics(invalidations, renders, sends, revision, isActive(), isSuspended(), lastError);
        }

        BukkitTask timeout;
        long loadGeneration;
        CompletableFuture<Runnable> pending;
        ViewContent<Player, ItemStack> logical;
        ViewContent<Player, ItemStack> shown;
        Context displayed;

        Session(UUID owner, Context initial) {
            this.owner = owner;
            state = new ViewState(initial, this::invalidate);
        }

        void invalidate() {
            invalidations++;
            if (isActive() && stack.element().template.refreshPolicy().mode() == RefreshPolicy.Mode.ON_CHANGE) {
                dirtySessions.add(this);
            }
        }

        private void retireLoad() {
            loadGeneration++;
            if (pending != null) {
                pending.cancel(false);
            }
            pending = null;
        }

        @Override
        public <T> void load(CompletionStage<T> operation,
                             Consumer<LoadResult<T>> receive) {
            active();
            Objects.requireNonNull(operation);
            Objects.requireNonNull(receive);
            retireLoad();
            long generation = loadGeneration;
            receive.accept(new LoadResult.Loading<>());
            if (!isActive() || generation != loadGeneration) return;
            pending = operation.handle((value, error) -> (Runnable) () -> {
                if (!isActive() || loadGeneration != generation) return;
                if (error != null) {
                    receive.accept(new LoadResult.Error<>(error));
                } else if (value == null) {
                    receive.accept(new LoadResult.Error<>(new NullPointerException("Null load result")));
                } else {
                    receive.accept(new LoadResult.Ready<>(value));
                }
            }).toCompletableFuture();
            loadingSessions.add(this);
        }

        Frame frame(String target, Context arguments) {
            var template = registry.get(target);
            if (template == null) throw new IllegalArgumentException("Unknown view: " + target);
            return new Frame(template, new ViewState(arguments, this::invalidate), ticks, providers);
        }

        private void active() {
            mutationAllowed();
            if (!isActive() || suspended) throw new IllegalStateException("Inactive or suspended session");
        }

        @Override
        public boolean isSuspended() {
            return suspended && isActive();
        }

        @Override
        public <T> void requestInput(InputProvider<Player, T> provider, InputProvider.Request<T> request,
                                     Consumer<InputProvider.Result<T>> receive) {
            active();
            Objects.requireNonNull(receive);
            var ownerPlayer = player();
            revision++;
            suspended = true;
            disposePresentation();
            notifyHook(ViewLifecycle.Event.SUSPEND, ViewLifecycle.Reason.INPUT);
            retireLoad();
            long generation = loadGeneration;
            try {
                var operation = provider.open(ownerPlayer, request);
                if (!isActive() || generation != loadGeneration) return;
                pending = operation.handle((result, error) -> (Runnable) () -> {
                    if (!isActive() || generation != loadGeneration) return;
                    suspended = false;
                    notifyHook(ViewLifecycle.Event.RESUME, ViewLifecycle.Reason.INPUT);
                    if (error != null) {
                        receive.accept(new InputProvider.Result.Failure<>(error));
                    } else if (result == null || result instanceof InputProvider.Result.Success<T> success && !request.type().isInstance(success.value())) {
                        receive.accept(new InputProvider.Result.Failure<>(new IllegalArgumentException("Invalid input result")));
                    } else {
                        receive.accept(result);
                    }
                }).toCompletableFuture();
                loadingSessions.add(this);
            } catch (RuntimeException error) {
                if (!isActive() || generation != loadGeneration) return;
                suspended = false;
                notifyHook(ViewLifecycle.Event.RESUME, ViewLifecycle.Reason.INPUT);
                receive.accept(new InputProvider.Result.Failure<>(error));
            }
        }

        @Override
        public UUID id() {
            return id;
        }

        @Override
        public Player player() {
            active();
            return Objects.requireNonNull(Bukkit.getPlayer(owner));
        }

        @Override
        public long revision() {
            return revision;
        }

        @Override
        public long frameTicks() {
            active();
            var frame = stack.element();
            return frame.elapsed + ticks - frame.resumed;
        }

        @Override
        public boolean isActive() {
            return sessions.get(owner) == this;
        }

        @Override
        public ViewState state() {
            return state;
        }

        @Override
        public ViewState locals() {
            active();
            return stack.element().locals;
        }

        @Override
        public Map<String, Object> inputs() {
            active();
            return Map.copyOf(stack.element().draft);
        }

        @Override
        public void push(String id, Context arguments) {
            active();
            if (stack.size() >= 32) throw new IllegalStateException("Navigation depth exceeds 32");
            var next = frame(id, arguments);
            present(next);
            retireLoad();
            stack.element().elapsed += ticks - stack.element().resumed;
            stack.push(next);
            notifyHook(ViewLifecycle.Event.SUSPEND, ViewLifecycle.Reason.PUSH);
            notifyHook(ViewLifecycle.Event.OPEN, ViewLifecycle.Reason.PUSH);
        }

        @Override
        public void replace(String id, Context arguments) {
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
                parent.resumed = ticks;
                present(parent);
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
            var snapshot = evaluate(frame);
            if (shownRenderer == renderer(frame, player(), logical) && shownRevision == revision && (ticks - sentAt < frame.template.refreshPolicy().intervalTicks()
                || logical.equals(shown) && sameDisplayContext(snapshot, displayed))) {
                return;
            }
            send(frame, snapshot);
        }

        private boolean sameDisplayContext(Context next, Context previous) {
            // A skipped send retains the clock sample of the displayed revision.
            return next.toBuilder().remove("animation.elapsed").build().values()
                .equals(previous.toBuilder().remove("animation.elapsed").build().values());
        }

        @Override
        public void close() {
            mutationAllowed();
            end(ViewLifecycle.Reason.EXPLICIT);
        }

        void end(ViewLifecycle.Reason reason) {
            if (ended) return;
            ended = true;
            revision++;
            disposePresentation();
            if (timeout != null) {
                timeout.cancel();
            }
            retireLoad();
            loadingSessions.remove(this);
            sessions.remove(owner, this);
            intervalSessions.remove(this);
            dirtySessions.remove(this);
            stack.clear();
            shown = null;
            displayed = null;
            logical = null;
            notifyHook(ViewLifecycle.Event.CLOSE, reason);
        }

        private Context evaluate(Frame frame) {
            var player = Objects.requireNonNull(Bukkit.getPlayer(owner), "Disconnected player");
            var builder = state.snapshot().toBuilder();
            frame.locals.snapshot().values().forEach(builder::put);
            builder.put("animation.elapsed", frame.elapsed + (ticks - frame.resumed));
            var snapshot = computed.evaluate(renderContext.apply(player, builder.build()));
            logical = frame.template.render(player, snapshot);
            renders++;
            lastEvaluation = ticks;
            return snapshot;
        }

        private void present(Frame frame) {
            var snapshot = evaluate(frame);
            send(frame, snapshot);
        }

        private void send(Frame frame, Context snapshot) {
            var player = Objects.requireNonNull(Bukkit.getPlayer(owner), "Disconnected player");
            var content = logical;
            var renderer = renderer(frame, player, content);
            long next = revision + 1;
            var request = new Renderer.Request<>(player, id, next, snapshot, content, frame.draft, pack(player),
                (actor, index, fields, guard) -> dispatch(frame, next, index, actor, fields, guard, renderer));
            presenting = true;
            disposePresentation();
            try {
                if (renderer == PaperDialogRenderers.NATIVE && openEditor(frame, player, content, next)) {
                    presentation = Renderer.Handle.NONE;
                } else {
                    presentation = Objects.requireNonNull(renderer.present(request), "Missing renderer handle");
                }
            } catch (RuntimeException failure) {
                end(ViewLifecycle.Reason.EXPLICIT);
                throw failure;
            } finally {
                presenting = false;
            }
            revision = next;
            shownRevision = next;
            shownRenderer = renderer;
            sentAt = ticks;
            sends++;
            if (frame.template.refreshPolicy().mode() == RefreshPolicy.Mode.INTERVAL) {
                intervalSessions.add(this);
            } else {
                intervalSessions.remove(this);
            }
            shown = content;
            displayed = snapshot;
            dirtySessions.remove(this);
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

        private boolean openEditor(Frame frame, Player player, ViewContent<Player, ItemStack> content, long next) {
            if (frame.nativeEditor || content.inputs().size() != 1
                || !(content.inputs().getFirst() instanceof ViewContent.TextInput input)) {
                return false;
            }
            var editor = editors.get(input.id());
            int submit = buttonWithIntent(content, ActionIntent.SUBMIT);
            int cancel = buttonWithIntent(content, ActionIntent.CANCEL);
            if (editor == null || submit < 0 || cancel < 0 || content.buttons().size() != 2) return false;
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (!isActive() || revision != next || stack.peek() != frame) return;
                var draft = frame.draft.get(input.id());
                var field = draft instanceof String name && input.accepts(name)
                    ? new ViewContent.TextInput(input.id(), input.label(), name, input.maxLength()) : input;
                requestInput((p, request) -> editor.open(p, field), new InputProvider.Request<>(field.id(), String.class), result -> {
                    if (result instanceof InputProvider.Result.Failure<String>) {
                        frame.nativeEditor = true;
                        present(frame);
                    } else if (result instanceof InputProvider.Result.Success<String> success) {
                        dispatch(frame, revision, submit, player, Map.of(field.id(), success.value()), null, null);
                    } else {
                        dispatch(frame, revision, cancel, player, Map.of(), null, null);
                    }
                });
            });
            return true;
        }

        private void dispatch(Frame frame, long next, int index, Player sender, Map<String, ?> fields, Predicate<Context> guard,
                              Renderer<Player, ItemStack> renderer) {
            if (!Bukkit.isPrimaryThread() || sender == null || presenting || !sender.getUniqueId().equals(owner) || !isActive() || suspended || revision != next
                || stack.peek() != frame || index < 0 || index >= shown.buttons().size()) {
                return;
            }
            if (renderer != null && !renderer.available(sender, shown)) return;
            if (guard != null && !guard.test(evaluate(frame))) return;
            revision++;
            var button = shown.buttons().get(index);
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
            try {
                button.action().execute(new ActionContext<>(sender, this, displayed, new InputValues(submission),
                    new YamlMapping()));
            } catch (RuntimeException failure) {
                lastError = failure.getClass().getName();
                plugin.getLogger().warning("Dialog action failed in session " + id);
                sender.sendPlainMessage("Dialog action failed.");
                close();
            }
            if (isActive() && revision == next + 1 && frame.template.refreshPolicy().mode() == RefreshPolicy.Mode.ON_ACTION) {
                refresh();
            }
        }
    }

    private static int buttonWithIntent(ViewContent<Player, ItemStack> content, ActionIntent intent) {
        int found = -1;
        for (int index = 0; index < content.buttons().size(); index++) {
            if (content.buttons().get(index).intent() != intent) continue;
            if (found >= 0) return -1;
            found = index;
        }
        return found;
    }
}
