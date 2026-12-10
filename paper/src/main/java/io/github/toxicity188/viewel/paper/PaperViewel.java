package io.github.toxicity188.viewel.paper;

import io.github.toxicity188.itemel.Itemel;
import io.github.toxicity188.lexel.Lexel;
import io.github.toxicity188.lexel.context.Context;
import io.github.toxicity188.viewel.*;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.*;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import net.kyori.adventure.text.event.ClickCallback;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import java.time.Duration;
import java.util.*;
import java.util.function.*;
import io.github.toxicity188.gaml.tree.YamlElement;
import io.github.toxicity188.lexel.ComponentTemplate;
import io.github.toxicity188.itemel.ItemTemplate;

/** Main-thread native Dialog engine. Logical teardown never closes a foreign screen. */
public final class PaperViewel implements Viewel<Player,ItemStack>, Listener {
    private final Plugin plugin;
    private final Lexel<Player> lexel;
    private final Itemel<Player,ItemStack> itemel;
    private final ComputedState computed;
    private final ViewLifecycle<Player> lifecycle;
    private PaperCanvas canvas;
    private boolean notifying;
    private final Map<String,TextEditor> editors;
    private final BiFunction<Player,Context,Context> renderContext;
    /** Platform editor for a validated single-field form. Return Cancel on a user close. */
    @FunctionalInterface public interface TextEditor {
        java.util.concurrent.CompletionStage<InputProvider.Result<String>> open(Player player,ViewContent.TextInput input);
    }
    private final Map<String,Function<YamlElement,ComponentTemplate<Player>>> texts;
    private final Map<String,Function<YamlElement,ItemTemplate<Player,ItemStack>>> items;
    private final Map<String,Function<YamlElement,BiConsumer<ViewSession<Player>,Context>>> actions;
    private Map<String,ViewTemplate<Player,ItemStack>> views;
    private final Map<UUID,Session> sessions = new HashMap<>();
    private final Set<Session> dirtySessions = new LinkedHashSet<>();
    private final Set<Session> loadingSessions = new LinkedHashSet<>();
    private final Set<Session> intervalSessions = new LinkedHashSet<>();
    private long ticks;
    private final org.bukkit.scheduler.BukkitTask updateTask;
    private boolean closed;

    private PaperViewel(Builder builder) {
        plugin = builder.plugin;
        lexel = builder.lexel;
        itemel = builder.itemel;
        computed = new ComputedState(builder.computed);
        lifecycle = builder.lifecycle;
        canvas=builder.canvas;
        editors=Map.copyOf(builder.editors);
        renderContext=builder.renderContext;
        texts = Map.copyOf(builder.texts);
        items = Map.copyOf(builder.items);
        actions = Map.copyOf(builder.actions);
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
                try { pending.join().run(); }
                catch (RuntimeException failure) { plugin.getLogger().warning("View load failed for " + session.id()); }
            }
        }
        for (var session : List.copyOf(dirtySessions)) {
            if (!session.isActive()) continue;
            if (ticks - session.lastEvaluation < session.stack.element().template.refreshPolicy().intervalTicks()) continue;
            dirtySessions.remove(session);
            try { session.evaluate(session.stack.element()); }
            catch (RuntimeException failure) {
                session.lastError = failure.getClass().getName();
                plugin.getLogger().warning("View evaluation failed for " + session.id());
            }
        }
    }

    public static Builder builder(Plugin plugin, Lexel<Player> lexel, Itemel<Player,ItemStack> itemel) {
        return new Builder(plugin, lexel, itemel);
    }

    public static final class Builder {
        private final Map<String,TextEditor> editors=new HashMap<>();
        private BiFunction<Player,Context,Context> renderContext=(player,state)->state;
        /** Samples host-owned values once per logical render on the Paper thread, before computed values. */
        public Builder renderContext(BiFunction<Player,Context,Context> provider) { renderContext=Objects.requireNonNull(provider); return this; }
        /** Opts a single text field into an external editor for a two-button submit/cancel form. */
        public Builder textEditor(String inputId,TextEditor editor) { if(editors.putIfAbsent(inputId,Objects.requireNonNull(editor))!=null) throw new IllegalArgumentException("Duplicate editor: "+inputId); return this; }
        private PaperCanvas canvas;
        public Builder canvas(PaperCanvas style) { canvas=Objects.requireNonNull(style); return this; }
        private final Plugin plugin;
        private final Lexel<Player> lexel;
        private final Itemel<Player,ItemStack> itemel;
        private final Map<String,ViewTemplate<Player,ItemStack>> views = new HashMap<>();
        private final List<ComputedState.Value<?>> computed = new ArrayList<>();
        private ViewLifecycle<Player> lifecycle = (session,event,reason) -> {};
        public Builder lifecycle(ViewLifecycle<Player> listener) {
            lifecycle = Objects.requireNonNull(listener);
            return this;
        }
        private final Map<String,Function<YamlElement,ComponentTemplate<Player>>> texts = new HashMap<>();
        private final Map<String,Function<YamlElement,ItemTemplate<Player,ItemStack>>> items = new HashMap<>();
        private final Map<String,Function<YamlElement,BiConsumer<ViewSession<Player>,Context>>> actions = new HashMap<>();
        private final Map<String,Consumer<ActionContext<Player>>> callbacks = new HashMap<>();
        public Builder callback(String id, Consumer<ActionContext<Player>> callback) {
            register(callbacks,id,callback); return this;
        }
        private static <V> void register(Map<String,V> registry, String id, V value) {
            if (!id.matches("[a-z0-9_.-]+:[a-z0-9_./-]+") || registry.putIfAbsent(id, Objects.requireNonNull(value)) != null)
                throw new IllegalArgumentException("Invalid or duplicate provider id: " + id);
        }
        public Builder textProvider(String id, Function<YamlElement,ComponentTemplate<Player>> provider) {
            register(texts,id,provider); return this;
        }
        public Builder textProvider(String id, TextProvider<Player,ItemStack> provider) {
            var context = new ViewCompileContext<>(lexel,itemel,id);
            return textProvider(id,node -> provider.compile(node,context));
        }
        public Builder itemProvider(String id, ItemProvider<Player,ItemStack> provider) {
            var context = new ViewCompileContext<>(lexel,itemel,id);
            return itemProvider(id,node -> provider.compile(node,context));
        }
        public Builder actionProvider(String id, ActionProvider<Player,ItemStack> provider) {
            var context = new ViewCompileContext<>(lexel,itemel,id);
            return actionProvider(id,node -> provider.compile(node,context));
        }
        public Builder itemProvider(String id, Function<YamlElement,ItemTemplate<Player,ItemStack>> provider) {
            register(items,id,provider); return this;
        }
        public Builder actionProvider(String id, Function<YamlElement,BiConsumer<ViewSession<Player>,Context>> provider) {
            register(actions,id,provider); return this;
        }
        public Builder computed(ComputedState.Value<?> value) {
            computed.add(Objects.requireNonNull(value));
            return this;
        }
        private Builder(Plugin plugin, Lexel<Player> lexel, Itemel<Player,ItemStack> itemel) {
            this.plugin = Objects.requireNonNull(plugin);
            this.lexel = Objects.requireNonNull(lexel);
            this.itemel = Objects.requireNonNull(itemel);
            if (itemel.lexel() != lexel) throw new IllegalArgumentException("Itemel must share Lexel");
            var binder = io.github.toxicity188.itemel.ItemelGaml.registerDefinitions(new io.github.toxicity188.gaml.GamlBuilder()).create();
            items.put("itemel", payload -> itemel.parse(Objects.requireNonNull(binder.fromYamlTree(payload,
                    io.github.toxicity188.itemel.ItemDefinition.class))));
        }
        public Builder view(String id, ViewTemplate<Player,ItemStack> template) {
            if (views.putIfAbsent(id, Objects.requireNonNull(template)) != null)
                throw new IllegalArgumentException("Duplicate view: " + id);
            return this;
        }
        public PaperViewel create() {
            var named = Map.copyOf(callbacks);
            actions.put("message", payload -> {
                var fields = payload.asMapping();
                if (!fields.entries().keySet().equals(Set.of("text")))
                    throw new IllegalArgumentException("Expected message text");
                var message = lexel.parse(Objects.requireNonNull(fields.get("text")).asScalar().asString());
                return (session,context) -> session.player().sendMessage(message.build(session.player(),context));
            });
            actions.put("sound", payload -> {
                var fields = payload.asMapping();
                if (!fields.entries().keySet().equals(Set.of("key"))) throw new IllegalArgumentException("Expected sound key");
                var sound = net.kyori.adventure.sound.Sound.sound(net.kyori.adventure.key.Key.key(
                        Objects.requireNonNull(fields.get("key")).asScalar().asString()),net.kyori.adventure.sound.Sound.Source.MASTER,1,1);
                return (session,context) -> session.player().playSound(sound);
            });
            actions.put("callback", payload -> {
                var fields = payload.asMapping();
                if (!Set.of("id","arguments").containsAll(fields.entries().keySet()))
                    throw new IllegalArgumentException("Unexpected callback fields");
                var id = Objects.requireNonNull(fields.get("id"), "Missing callback id").asScalar().asString();
                var callback = named.get(id);
                if (callback == null) throw new IllegalArgumentException("Unknown callback: " + id);
                var node = fields.get("arguments");
                var args = node == null ? new io.github.toxicity188.gaml.tree.YamlMapping() : node.asMapping();
                return (s,c) -> callback.accept(new ActionContext<>(s.player(), s, c, args));
            });
            return new PaperViewel(this);
        }
    }

    @Override public Lexel<Player> lexel() { return lexel; }
    @Override public Itemel<Player,ItemStack> itemel() { return itemel; }
    @Override public ViewTemplate<Player,ItemStack> parse(ViewDefinition definition) {
        return ViewelGaml.compile(lexel, definition, texts, actions, items, ItemStack::clone);
    }
    @Override public Map<String,ViewTemplate<Player,ItemStack>> registry() { return views; }
    @Override public void reload(Map<String,ViewDefinition> definitions) {
        reload(definitions,canvas);
    }
    /** Publishes definitions and their font mapping together on the server thread. Existing sessions pin both. */
    public void reload(Map<String,ViewDefinition> definitions,PaperCanvas candidateStyle) {
        mutationAllowed();
        if (closed) throw new IllegalStateException("Closed engine");
        var candidate = new HashMap<String,ViewTemplate<Player,ItemStack>>();
        for (var entry : definitions.entrySet()) {
            var fields = entry.getValue().fields();
            var buttons = fields.get("buttons");
            if (buttons != null) for (var node : buttons.asSequence()) {
                var button = node.asMapping();
                var actionNode = button.get("action");
                if (actionNode == null) continue;
                var action = actionNode.asMapping();
                var type = action.get("type");
                var target = action.get("target");
                if (type != null && Set.of("push","replace").contains(type.asScalar().asString())
                        && target != null && !definitions.containsKey(target.asScalar().asString()))
                    throw new IllegalArgumentException("Unknown navigation target in " + entry.getKey());
            }
            candidate.put(entry.getKey(), parse(entry.getValue()));
        }
        views = Map.copyOf(candidate);
        canvas=candidateStyle;
    }
    @Override public ViewSession<Player> open(Player player, String id, Context context) {
        if (closed) throw new IllegalStateException("Closed engine");
        mutationAllowed();
        var session = new Session(player.getUniqueId(), context);
        var frame = session.frame(id, Context.empty());
        session.present(frame);
        session.stack.push(frame);
        var old = sessions.put(player.getUniqueId(), session);
        if (old != null) old.end(ViewLifecycle.Reason.REPLACE);
        session.timeout = Bukkit.getScheduler().runTaskLater(plugin, () -> session.end(ViewLifecycle.Reason.TIMEOUT), 20L * 60 * 5);
        session.notifyHook(ViewLifecycle.Event.OPEN,ViewLifecycle.Reason.OPEN);
        return session;
    }
    @Override public Optional<ViewSession<Player>> session(Player player) {
        return Optional.ofNullable(sessions.get(player.getUniqueId()));
    }
    @Override public void invalidate(Player player, String key) {
        var session = sessions.get(player.getUniqueId());
        if (session != null) {
            var watch = session.stack.element().template.refreshPolicy().watch();
            if (watch.isEmpty() || watch.contains(key)) session.invalidate();
        }
    }
    @EventHandler public void onQuit(PlayerQuitEvent event) {
        var session = sessions.get(event.getPlayer().getUniqueId());
        if (session != null) session.end(ViewLifecycle.Reason.QUIT);
    }
    @EventHandler public void onEquipment(io.papermc.paper.event.entity.EntityEquipmentChangedEvent event) {
        if (event.getEntity() instanceof Player player) invalidate(player, "equipment");
    }
    @EventHandler public void onLocale(org.bukkit.event.player.PlayerLocaleChangeEvent event) {
        invalidate(event.getPlayer(), "locale");
    }
    @EventHandler public void onDisable(PluginDisableEvent event) { if (event.getPlugin() == plugin) close(); }
    @Override public void close() {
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
        final ViewTemplate<Player,ItemStack> template;
        final ViewState locals;
        final Map<String,Object> draft = new HashMap<>();
        boolean nativeEditor;
        long elapsed;
        long resumed;
        Frame(ViewTemplate<Player,ItemStack> template, ViewState locals, long ticks) {
            this.template = template; this.locals = locals; resumed = ticks;
        }
    }
    private final class Session implements ViewSession<Player> {
        final UUID owner;
        final UUID id = UUID.randomUUID();
        final PaperCanvas canvas=PaperViewel.this.canvas;
        final Map<String,ViewTemplate<Player,ItemStack>> registry = views;
        final Deque<Frame> stack = new ArrayDeque<>();
        final ViewState state;
        long revision;
        boolean suspended;
        boolean ended;
        void notifyHook(ViewLifecycle.Event event, ViewLifecycle.Reason reason) {
            notifying = true;
            try { lifecycle.changed(this,event,reason); }
            catch (RuntimeException failure) { plugin.getLogger().warning("Lifecycle hook failed for " + id); }
            finally { notifying = false; }
        }
        long lastEvaluation;
        long invalidations, renders, sends;
        long shownRevision;
        boolean shownCanvas;
        long sentAt;
        String lastError;
        @Override public SessionDiagnostics diagnostics() {
            return new SessionDiagnostics(invalidations,renders,sends,revision,isActive(),isSuspended(),lastError);
        }
        org.bukkit.scheduler.BukkitTask timeout;
        long loadGeneration;
        java.util.concurrent.CompletableFuture<Runnable> pending;
        ViewContent<Player,ItemStack> logical;
        ViewContent<Player,ItemStack> shown;
        Context displayed;
        Session(UUID owner, Context initial) {
            this.owner = owner;
            state = new ViewState(initial, this::invalidate);
        }
        void invalidate() {
            invalidations++;
            if (isActive() && stack.element().template.refreshPolicy().mode() == RefreshPolicy.Mode.ON_CHANGE) dirtySessions.add(this);
        }
        private void retireLoad() {
            loadGeneration++;
            if (pending != null) pending.cancel(false);
            pending = null;
        }
        @Override public <T> void load(java.util.concurrent.CompletionStage<T> operation,
                java.util.function.Consumer<LoadResult<T>> receive) {
            active();
            Objects.requireNonNull(operation);
            Objects.requireNonNull(receive);
            retireLoad();
            long generation = loadGeneration;
            receive.accept(new LoadResult.Loading<>());
            if (!isActive() || generation != loadGeneration) return;
            pending = operation.handle((value,error) -> (Runnable) () -> {
                if (!isActive() || loadGeneration != generation) return;
                if (error != null) receive.accept(new LoadResult.Error<>(error));
                else if (value == null) receive.accept(new LoadResult.Error<>(new NullPointerException("Null load result")));
                else receive.accept(new LoadResult.Ready<>(value));
            }).toCompletableFuture();
            loadingSessions.add(this);
        }
        Frame frame(String target, Context arguments) {
            var template = registry.get(target);
            if (template == null) throw new IllegalArgumentException("Unknown view: " + target);
            return new Frame(template, new ViewState(arguments, this::invalidate), ticks);
        }
        private void active() {
            mutationAllowed();
            if (!isActive() || suspended) throw new IllegalStateException("Inactive or suspended session");
        }
        @Override public boolean isSuspended() { return suspended && isActive(); }
        @Override public <T> void requestInput(InputProvider<Player,T> provider, InputProvider.Request<T> request,
                Consumer<InputProvider.Result<T>> receive) {
            active();
            Objects.requireNonNull(receive);
            var ownerPlayer = player();
            revision++;
            suspended = true;
            notifyHook(ViewLifecycle.Event.SUSPEND,ViewLifecycle.Reason.INPUT);
            retireLoad();
            long generation = loadGeneration;
            try {
                var operation = provider.open(ownerPlayer,request);
                if (!isActive() || generation != loadGeneration) return;
                pending = operation.handle((result,error) -> (Runnable) () -> {
                    if (!isActive() || generation != loadGeneration) return;
                    suspended = false;
                    notifyHook(ViewLifecycle.Event.RESUME,ViewLifecycle.Reason.INPUT);
                    if (error != null) receive.accept(new InputProvider.Result.Failure<>(error));
                    else if (result == null || result instanceof InputProvider.Result.Success<T> success && !request.type().isInstance(success.value()))
                        receive.accept(new InputProvider.Result.Failure<>(new IllegalArgumentException("Invalid input result")));
                    else receive.accept(result);
                }).toCompletableFuture();
                loadingSessions.add(this);
            } catch (RuntimeException error) {
                if (!isActive() || generation != loadGeneration) return;
                suspended = false;
                notifyHook(ViewLifecycle.Event.RESUME,ViewLifecycle.Reason.INPUT);
                receive.accept(new InputProvider.Result.Failure<>(error));
            }
        }
        @Override public UUID id() { return id; }
        @Override public Player player() { active(); return Objects.requireNonNull(Bukkit.getPlayer(owner)); }
        @Override public long revision() { return revision; }
        @Override public long frameTicks() {
            active();
            var frame = stack.element();
            return frame.elapsed + ticks - frame.resumed;
        }
        @Override public boolean isActive() { return sessions.get(owner) == this; }
        @Override public ViewState state() { return state; }
        @Override public ViewState locals() { active(); return stack.element().locals; }
        @Override public Map<String,Object> inputs() { active(); return Map.copyOf(stack.element().draft); }
        @Override public void push(String id, Context arguments) {
            active();
            if (stack.size() >= 32) throw new IllegalStateException("Navigation depth exceeds 32");
            var next = frame(id, arguments);
            present(next);
            retireLoad();
            stack.element().elapsed += ticks - stack.element().resumed;
            stack.push(next);
            notifyHook(ViewLifecycle.Event.SUSPEND,ViewLifecycle.Reason.PUSH);
            notifyHook(ViewLifecycle.Event.OPEN,ViewLifecycle.Reason.PUSH);
        }
        @Override public void replace(String id, Context arguments) {
            active();
            var next = frame(id, arguments);
            present(next);
            retireLoad();
            stack.pop();
            stack.push(next);
            notifyHook(ViewLifecycle.Event.CLOSE,ViewLifecycle.Reason.REPLACE);
            notifyHook(ViewLifecycle.Event.OPEN,ViewLifecycle.Reason.REPLACE);
        }
        @Override public void back() {
            active();
            var frames = stack.iterator();
            frames.next();
            if (frames.hasNext()) {
                var parent = frames.next();
                parent.resumed = ticks;
                present(parent);
                retireLoad();
                stack.pop();
                notifyHook(ViewLifecycle.Event.CLOSE,ViewLifecycle.Reason.BACK);
                notifyHook(ViewLifecycle.Event.RESUME,ViewLifecycle.Reason.BACK);
            }
        }
        @Override public void refresh() {
            active();
            var frame = stack.element();
            var snapshot = evaluate(frame);
            if (shownCanvas==useCanvas(frame,logical) && shownRevision == revision && (ticks - sentAt < frame.template.refreshPolicy().intervalTicks()
                    || logical.equals(shown) && sameDisplayContext(snapshot,displayed))) return;
            send(frame,snapshot);
        }
        private boolean sameDisplayContext(Context next, Context previous) {
            // A skipped send retains the clock sample of the displayed revision.
            return next.toBuilder().remove("animation.elapsed").build().values()
                    .equals(previous.toBuilder().remove("animation.elapsed").build().values());
        }
        @Override public void close() {
            mutationAllowed();
            end(ViewLifecycle.Reason.EXPLICIT);
        }
        void end(ViewLifecycle.Reason reason) {
            if (ended) return;
            ended = true;
            if (timeout != null) timeout.cancel();
            retireLoad();
            loadingSessions.remove(this);
            sessions.remove(owner, this);
            intervalSessions.remove(this);
            dirtySessions.remove(this);
            stack.clear();
            shown = null;
            displayed = null;
            logical = null;
            notifyHook(ViewLifecycle.Event.CLOSE,reason);
        }
        private Context evaluate(Frame frame) {
            var player = Objects.requireNonNull(Bukkit.getPlayer(owner), "Disconnected player");
            var builder = state.snapshot().toBuilder();
            frame.locals.snapshot().values().forEach(builder::put);
            builder.put("animation.elapsed",frame.elapsed + (ticks - frame.resumed));
            var snapshot = computed.evaluate(renderContext.apply(player,builder.build()));
            logical = frame.template.render(player, snapshot);
            renders++;
            lastEvaluation = ticks;
            return snapshot;
        }
        private void present(Frame frame) {
            var snapshot = evaluate(frame);
            send(frame,snapshot);
        }
        private void send(Frame frame, Context snapshot) {
            var player = Objects.requireNonNull(Bukkit.getPlayer(owner), "Disconnected player");
            var content = logical;
            long next = revision + 1;
            boolean useCanvas=useCanvas(frame,content);
            var buttons = new ArrayList<ActionButton>();
            for (int i = 0; !useCanvas && i < content.buttons().size(); i++) {
                int index = i;
                var callback = DialogAction.customClick((response, audience) -> dispatch(frame,next,index,audience,response,false), callbackOptions());
                var button = content.buttons().get(i);
                buttons.add(ActionButton.create(button.label(), button.tooltip(), button.width(), callback));
            }
            var base = DialogBase.builder(content.title())
                    .pause(content.layout().pause()).canCloseWithEscape(content.layout().escape())
                    .inputs(content.inputs().stream().map(input -> nativeInput(input,frame.draft.get(input.id()))).toList())
                    .body(useCanvas ? canvas.paint(frame.template.canvas().orElseThrow(),content,snapshot,index ->
                            net.kyori.adventure.text.event.ClickEvent.callback(audience -> dispatch(frame,next,index,audience,null,true),callbackOptions()), key -> Objects.requireNonNull(frame.template.captions().get(key),"Unknown canvas caption: "+key).build(player,snapshot)) :
                            nativeBody(content)).build();
            var type = useCanvas ? DialogType.notice() : switch (content.layout().kind()) {
                case AUTO -> buttons.isEmpty() ? DialogType.notice() : DialogType.multiAction(buttons,null,content.layout().columns());
                case MULTI_ACTION -> DialogType.multiAction(buttons,null,content.layout().columns());
                case NOTICE -> buttons.isEmpty() ? DialogType.notice() : DialogType.notice(buttons.getFirst());
                case CONFIRMATION -> DialogType.confirmation(buttons.getFirst(),buttons.getLast());
            };
            var dialog = Dialog.create(factory -> factory.empty().base(base).type(type));
            TextEditor editor=!frame.nativeEditor && content.inputs().size()==1 && content.inputs().getFirst() instanceof ViewContent.TextInput t &&
                    content.buttons().size()==2 && content.buttons().getFirst().readsInputs() && !content.buttons().getLast().readsInputs() ? editors.get(t.id()):null;
            try { if(editor==null) player.showDialog(dialog);
                else Bukkit.getScheduler().runTask(plugin,()->{
                    if(!isActive() || revision!=next || stack.peek()!=frame) return;
                    var input=(ViewContent.TextInput)content.inputs().getFirst();
                    var draft=frame.draft.get(input.id());
                    var field=draft instanceof String value && input.accepts(value)?new ViewContent.TextInput(input.id(),input.label(),value,input.maxLength()):input;
                    requestInput((p,request)->editor.open(p,field),new InputProvider.Request<>(field.id(),String.class),result->{
                        if(result instanceof InputProvider.Result.Failure<String>) { frame.nativeEditor=true; present(frame); }
                        else if(result instanceof InputProvider.Result.Success<String> success) {
                            dispatch(frame,revision,0,player,null,false,Map.of(field.id(),success.value()));
                        } else dispatch(frame,revision,1,player,null,false,Map.of());
                    });
                });
            }
            catch (RuntimeException failure) { PaperViewel.this.close(player); throw failure; }
            revision = next;
            shownRevision = next;
            shownCanvas=useCanvas;
            sentAt = ticks;
            sends++;
            if (frame.template.refreshPolicy().mode() == RefreshPolicy.Mode.INTERVAL) intervalSessions.add(this);
            else intervalSessions.remove(this);
            shown = content;
            displayed = snapshot;
            dirtySessions.remove(this);
        }
        private boolean useCanvas(Frame frame, ViewContent<Player,ItemStack> content) {
            var player=Bukkit.getPlayer(owner);
            return canvas!=null && frame.template.canvas().isPresent() && content.inputs().isEmpty() && player!=null && canvas.applied().test(player);
        }
        private void dispatch(Frame frame,long next,int index,net.kyori.adventure.audience.Audience audience,
                              io.papermc.paper.dialog.DialogResponseView response,boolean glyph) {
            dispatch(frame,next,index,audience,response,glyph,Map.of());
        }
        private void dispatch(Frame frame,long next,int index,net.kyori.adventure.audience.Audience audience,
                              io.papermc.paper.dialog.DialogResponseView response,boolean glyph,Map<String,Object> external) {
                    if (audience instanceof Player sender && sender.getUniqueId().equals(owner)
                            && isActive() && revision == next && stack.peek()==frame && (!glyph || canvas.applied().test(sender))) {
                        if(glyph) {
                            var elements=frame.template.canvas().orElseThrow().elements();
                            if(!elements.isEmpty()) {
                                var current=evaluate(frame);
                                if(elements.stream().noneMatch(e -> e.action() && e.index()==index && e.active(current))) return;
                            }
                        }
                        revision++;
                        var submission = new HashMap<String,Object>();
                        for (var input : shown.buttons().get(index).readsInputs() ? shown.inputs() : List.<ViewContent.Input>of()) {
                            Object value = response==null ? external.get(input.id()) : switch (input) {
                                case ViewContent.TextInput ignored -> response.getText(input.id());
                                case ViewContent.ChoiceInput ignored -> response.getText(input.id());
                                case ViewContent.NumberInput ignored -> response.getFloat(input.id());
                                case ViewContent.BooleanInput ignored -> response.getBoolean(input.id());
                            };
                            if (!input.accepts(value)) {
                                sender.sendPlainMessage("Please enter a valid value.");
                                refresh();
                                return;
                            }
                            submission.put(input.id(), value);
                        }
                        stack.element().draft.putAll(submission);
                        try { shown.buttons().get(index).action().accept(this, displayed); }
                        catch (RuntimeException failure) {
                            lastError = failure.getClass().getName();
                            plugin.getLogger().warning("Dialog action failed in session " + id);
                            sender.sendPlainMessage("Dialog action failed.");
                            close();
                        }
                        if (isActive() && revision == next + 1 && frame.template.refreshPolicy().mode() == RefreshPolicy.Mode.ON_ACTION) refresh();
                    }
        }
        private static ClickCallback.Options callbackOptions() { return ClickCallback.Options.builder().uses(1).lifetime(Duration.ofMinutes(5)).build(); }
        private static List<DialogBody> nativeBody(ViewContent<Player,ItemStack> content) {
            return content.body().stream().map(body -> switch (body) {
                        case ViewContent.Text<ItemStack> text -> (DialogBody) DialogBody.plainMessage(text.component());
                        case ViewContent.Item<ItemStack> item -> {
                            if (item.value().isEmpty()) throw new IllegalArgumentException("Empty item body");
                            yield DialogBody.item(item.value().clone()).build();
                        }
                    }).toList();
        }
    }
    private static DialogInput nativeInput(ViewContent.Input input, Object draft) {
        boolean restored = input.accepts(draft);
        return switch (input) {
            case ViewContent.TextInput t -> DialogInput.text(t.id(), t.label()).maxLength(t.maxLength())
                    .initial(restored ? (String) draft : t.initial()).build();
            case ViewContent.BooleanInput b -> DialogInput.bool(b.id(), b.label(), restored ? (boolean) draft : b.initial(), "true", "false");
            case ViewContent.NumberInput n -> DialogInput.numberRange(n.id(),200,n.label(),"options.generic_value",
                    n.min(),n.max(),restored ? (float) draft : n.initial(),n.step());
            case ViewContent.ChoiceInput c -> DialogInput.singleOption(c.id(),200,c.choices().entrySet().stream()
                    .map(e -> io.papermc.paper.registry.data.dialog.input.SingleOptionDialogInput.OptionEntry.create(
                            e.getKey(),e.getValue(),e.getKey().equals(restored ? draft : c.initial()))).toList(),c.label(),true);
        };
    }
}
