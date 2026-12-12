/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.internal;

import io.github.toxicity188.gaml.Gaml;
import io.github.toxicity188.gaml.tree.YamlElement;
import io.github.toxicity188.gaml.tree.YamlScalar;
import io.github.toxicity188.itemel.ItemTemplate;
import io.github.toxicity188.lexel.ComponentTemplate;
import io.github.toxicity188.lexel.Lexel;
import io.github.toxicity188.lexel.config.ComponentDefinition;
import io.github.toxicity188.lexel.context.Context;
import io.github.toxicity188.viewel.action.ActionContext;
import io.github.toxicity188.viewel.action.ActionIntent;
import io.github.toxicity188.viewel.action.AnimationAction;
import io.github.toxicity188.viewel.action.CloseAction;
import io.github.toxicity188.viewel.action.ViewAction;
import io.github.toxicity188.viewel.animation.AnimationPlayback;
import io.github.toxicity188.viewel.animation.AnimationTemplate;
import io.github.toxicity188.viewel.animation.AnimationTrack;
import io.github.toxicity188.viewel.animation.Timeline;
import io.github.toxicity188.viewel.definition.ViewBundle;
import io.github.toxicity188.viewel.definition.ViewDefinition;
import io.github.toxicity188.viewel.definition.ViewelGaml;
import io.github.toxicity188.viewel.layout.CanvasLayout;
import io.github.toxicity188.viewel.render.Presentation;
import io.github.toxicity188.viewel.render.RendererProvider;
import io.github.toxicity188.viewel.session.RefreshPolicy;
import io.github.toxicity188.viewel.session.RefreshSafety;
import io.github.toxicity188.viewel.state.StateKey;
import io.github.toxicity188.viewel.state.ViewState;
import io.github.toxicity188.viewel.view.ViewBuilder;
import io.github.toxicity188.viewel.view.ViewContent;
import io.github.toxicity188.viewel.view.ViewTemplate;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

import static io.github.toxicity188.viewel.definition.ViewDefinition.*;

/**
 * Compiles reusable view templates with a fixed provider registry. Compilation has no session side effects.
 *
 * @param <P> player type
 * @param <I> item type
 * @since 1.0.0
 */
@ApiStatus.Internal
public final class ViewCompiler<P, I> {
    private final Gaml gaml;

    private final Set<String> downstreamKeys;
    private final Map<String, AnimationTemplate.Easing> easings;
    private final Lexel<P> lexel;
    private final Map<String, Function<YamlElement, ComponentTemplate<P>>> texts;
    private final Map<String, Function<YamlElement, ViewAction<P>>> actions;
    private final Map<String, Function<YamlElement, ItemTemplate<P, I>>> items;
    private final UnaryOperator<I> copy;
    private final Map<String, RendererProvider<P, I>> renderers;
    private final Map<String, ViewAction<P>> callbacks;
    private final Function<P, Audience> audience;

    /**
     * Creates a compiler with an immutable snapshot of the supplied providers.
     *
     * @param lexel   host text engine
     * @param texts   text providers keyed by ID
     * @param actions action providers keyed by ID
     * @param items   item providers keyed by ID
     * @param copy    operation for detaching a rendered item
     * @since 1.0.0
     */
    public ViewCompiler(
        Lexel<P> lexel,
        Map<String, Function<YamlElement, ComponentTemplate<P>>> texts,
        Map<String, Function<YamlElement, ViewAction<P>>> actions,
        Map<String, Function<YamlElement, ItemTemplate<P, I>>> items,
        UnaryOperator<I> copy
    ) {
        this(lexel, texts, actions, items, copy, Map.of(), Map.of(), ignored -> Audience.empty());
    }

    /**
     * Creates a compiler with fixed provider and renderer registries.
     *
     * @param lexel     host text engine
     * @param texts     text providers keyed by ID
     * @param actions   action providers keyed by ID
     * @param items     item providers keyed by ID
     * @param copy      operation for detaching a rendered item
     * @param renderers renderer providers keyed by ID
     * @param callbacks named compiled actions
     * @param audience  resolves the owner's platform audience
     * @since 1.0.0
     */
    public ViewCompiler(
        Lexel<P> lexel,
        Map<String, Function<YamlElement, ComponentTemplate<P>>> texts,
        Map<String, Function<YamlElement, ViewAction<P>>> actions,
        Map<String, Function<YamlElement, ItemTemplate<P, I>>> items,
        UnaryOperator<I> copy,
        Map<String, RendererProvider<P, I>> renderers,
        Map<String, ViewAction<P>> callbacks,
        Function<P, Audience> audience
    ) {
        this(lexel, texts, actions, items, copy, renderers, callbacks, audience, Map.of());
    }

    /**
     * Creates a compiler with fixed provider and renderer registries.
     *
     * @param lexel     host text engine
     * @param texts     text providers keyed by ID
     * @param actions   action providers keyed by ID
     * @param items     item providers keyed by ID
     * @param copy      operation for detaching a rendered item
     * @param renderers renderer providers keyed by ID
     * @param callbacks named compiled actions
     * @param curves registered extension easings
     * @param audience  resolves the owner's platform audience
     * @since 1.0.0
     */
    public ViewCompiler(
        Lexel<P> lexel,
        Map<String, Function<YamlElement, ComponentTemplate<P>>> texts,
        Map<String, Function<YamlElement, ViewAction<P>>> actions,
        Map<String, Function<YamlElement, ItemTemplate<P, I>>> items,
        UnaryOperator<I> copy,
        Map<String, RendererProvider<P, I>> renderers,
        Map<String, ViewAction<P>> callbacks,
        Function<P, Audience> audience,
        Map<String, AnimationTemplate.Easing> curves
    ) {
        this(ViewelGaml.builder().create(), lexel, texts, actions, items, copy, renderers, callbacks, audience,
            curves, Set.of());
    }

    /**
     * Creates a compiler with fixed provider and renderer registries.
     *
     * @param gaml shared declaration binder
     * @param lexel     host text engine
     * @param texts     text providers keyed by ID
     * @param actions   action providers keyed by ID
     * @param items     item providers keyed by ID
     * @param copy      operation for detaching a rendered item
     * @param renderers renderer providers keyed by ID
     * @param callbacks named compiled actions
     * @param downstreamKeys computed keys which depend transitively on animations
     * @param curves registered extension easings
     * @param audience  resolves the owner's platform audience
     * @since 1.0.0
     */
    public ViewCompiler(
        Gaml gaml,
        Lexel<P> lexel,
        Map<String, Function<YamlElement, ComponentTemplate<P>>> texts,
        Map<String, Function<YamlElement, ViewAction<P>>> actions,
        Map<String, Function<YamlElement, ItemTemplate<P, I>>> items,
        UnaryOperator<I> copy,
        Map<String, RendererProvider<P, I>> renderers,
        Map<String, ViewAction<P>> callbacks,
        Function<P, Audience> audience,
        Map<String, AnimationTemplate.Easing> curves,
        Set<String> downstreamKeys
    ) {
        this.gaml = Objects.requireNonNull(gaml);
        this.downstreamKeys = Set.copyOf(downstreamKeys);
        var registry = new HashMap<>(Map.of("linear", AnimationTemplate.Easing.LINEAR, "smoothstep", AnimationTemplate.Easing.SMOOTHSTEP));
        curves.forEach((id, easing) -> {
            if (registry.putIfAbsent(id, easing) != null) throw new IllegalArgumentException("Duplicate easing: " + id);
        });
        easings = Map.copyOf(registry);
        this.callbacks = Map.copyOf(callbacks);
        this.audience = Objects.requireNonNull(audience);
        this.renderers = Map.copyOf(renderers);
        this.lexel = Objects.requireNonNull(lexel);
        this.texts = Map.copyOf(texts);
        this.actions = Map.copyOf(actions);
        this.items = Map.copyOf(items);
        this.copy = Objects.requireNonNull(copy);
    }

    /**
     * Compiles one already self-contained declaration. Navigation targets are resolved by the session.
     *
     * @param definition source declaration
     * @return the reusable template
     * @since 1.0.0
     */
    public ViewTemplate<P, I> compile(ViewDefinition definition) {
        return compile(definition, definition.body(), definition.buttons(), null);
    }

    /**
     * Compiles a whole bundle before the caller can publish it to new sessions.
     *
     * @param bundle complete candidate bundle
     * @return immutable registry of compiled templates
     * @since 1.0.0
     */
    public Map<String, ViewTemplate<P, I>> compile(ViewBundle bundle) {
        return compile(bundle, Map.of());
    }

    /**
     * Resolves navigation against the union of initial templates and declarations.
     *
     * @param bundle source bundle
     * @param initial compiled templates in the initial registry
     * @return an immutable registry
     * @throws IllegalArgumentException if an ID is duplicated or a declaration is invalid
     * @since 1.0.0
     */
    public Map<String, ViewTemplate<P, I>> compile(ViewBundle bundle, Map<String, ViewTemplate<P, I>> initial) {
        var targets = new HashSet<>(initial.keySet());
        for (var id : bundle.views().keySet()) {
            if (!targets.add(id)) throw new IllegalArgumentException("Duplicate view: " + id);
        }
        bundle.fragments().keySet().forEach(id -> expand(List.of(new Include(id)), bundle.fragments()));
        bundle.buttonPresets().keySet().forEach(id -> resolve(new PresetButton(id, null), bundle.buttonPresets(), new HashSet<>()));
        var result = new LinkedHashMap<>(initial);
        bundle.views().forEach((id, definition) -> {
            try {
                var body = expand(definition.body(), bundle.fragments());
                var buttons = definition.buttons().stream().map(button -> resolve(button, bundle.buttonPresets(), new HashSet<>())).toList();
                result.put(id, compile(definition, body, buttons, targets));
            } catch (RuntimeException failure) {
                throw new IllegalArgumentException("Invalid view " + id + ": " + failure.getMessage(), failure);
            }
        });
        return Map.copyOf(result);
    }

    private static List<Body> expand(List<Body> body, Map<String, ViewBundle.Fragment> fragments) {
        var result = new ArrayList<Body>();
        expand(body, fragments, new HashSet<>(), result, new int[]{4096});
        return result;
    }

    private static void expand(
        List<Body> body,
        Map<String, ViewBundle.Fragment> fragments,
        Set<String> path,
        List<Body> result,
        int[] remaining
    ) {
        for (var element : body) {
            if (--remaining[0] < 0) throw new IllegalArgumentException("Fragment expansion limit exceeded");
            if (element instanceof Include(String id)) {
                var fragment = fragments.get(id);
                if (fragment == null || path.size() >= 32 || !path.add(id)) {
                    throw new IllegalArgumentException("Invalid fragment: " + id);
                }
                expand(fragment.body(), fragments, path, result, remaining);
                path.remove(id);
            } else {
                if (result.size() >= 1024) throw new IllegalArgumentException("Body element limit exceeded");
                result.add(element);
            }
        }
    }

    private static Button resolve(Button button, Map<String, Button> presets, Set<String> path) {
        if (!(button instanceof PresetButton(String preset, Provider label)) || !presets.containsKey(preset)) return button;
        if (path.size() >= 32 || !path.add(preset)) {
            throw new IllegalArgumentException("Cyclic or deep preset: " + preset);
        }
        var resolved = resolve(presets.get(preset), presets, path);
        path.remove(preset);
        if (label == null) return resolved;
        return switch (resolved) {
            case ActionButton explicit -> new ActionButton(explicit.id(), label, explicit.action(), explicit.intent());
            case PresetButton builtin -> new PresetButton(builtin.preset(), label);
        };
    }

    private ViewTemplate<P, I> compile(ViewDefinition definition, List<Body> body, List<Button> buttons, Set<String> targets) {
        var view = new ViewBuilder<P, I>(text(definition.title()));
        var layout = Objects.requireNonNullElse(definition.layout(), new Layout(null, null));
        var options = Objects.requireNonNullElse(definition.options(), new Options(null, null));
        view.layout(new ViewContent.Layout(enumValue(ViewContent.Kind.class, Objects.requireNonNullElse(layout.type(), "auto")),
            Objects.requireNonNullElse(layout.columns(), 1), !Boolean.FALSE.equals(options.canCloseWithEscape()),
            Boolean.TRUE.equals(options.pause())));

        var inputIds = new HashSet<String>();
        for (var input : definition.inputs()) {
            if (!inputIds.add(input.id())) throw new IllegalArgumentException("Duplicate input: " + input.id());
            compileInput(view, input);
        }
        var tracks = new LinkedHashMap<String, AnimationTrack<P, ?>>();
        for (var element : body) {
            if (element instanceof Track track && tracks.putIfAbsent(track.id(), compileTrack(track)) != null) {
                throw new IllegalArgumentException("Duplicate animation: " + track.id());
            }
            if (element instanceof Tween tween && tracks.putIfAbsent(tween.id(), compileTween(tween)) != null) {
                throw new IllegalArgumentException("Duplicate animation: " + tween.id());
            }
            compileBody(view, element);
        }
        if (buttons.size() > 1024) throw new IllegalArgumentException("Button limit exceeded");
        for (var button : buttons) {
            switch (button) {
                case PresetButton preset -> {
                    var simple = Simple.fromWireName(preset.preset());
                    if (simple == null) throw new IllegalArgumentException("Unknown preset: " + preset.preset());
                    var label = preset.label() == null ? (ComponentTemplate<P>) (p, c) -> Component.text(preset.preset())
                        : text(preset.label());
                    view.button(label, intent(simple, null, !inputIds.isEmpty()),
                        action(simple, body, targets, 0, new int[]{128}));
                }
                case ActionButton explicit -> view.button(text(explicit.label()), intent(explicit.action(), explicit.intent(), !inputIds.isEmpty()),
                    action(explicit.action(), body, targets, 0, new int[]{128}));
            }
        }
        var renderer = Objects.requireNonNullElse(definition.renderer(), "native");
        Presentation<P> settings;
        if (renderer.equals("canvas") && definition.canvas() != null && definition.rendererOptions() == null) {
            var captions = new LinkedHashMap<String, ComponentTemplate<P>>();
            definition.canvas().captions().forEach((id, provider) -> captions.put(id, text(provider)));
            settings = new Presentation.Canvas<>(CanvasCompiler.compile(definition.canvas(),
                Objects.requireNonNullElse(definition.theme(), "rpg")), captions);
        } else if (definition.canvas() != null || definition.theme() != null || renderer.equals("canvas")) {
            throw new IllegalArgumentException("Invalid renderer configuration: " + renderer);
        } else if (renderer.equals("native")) {
            if (definition.rendererOptions() != null) throw new IllegalArgumentException("Native renderer has no settings");
            settings = new Presentation.Native<>();
        } else {
            settings = new Presentation.Extension<>(renderer, definition.rendererOptions());
        }
        if (settings instanceof Presentation.Canvas<P> canvas) {
            for (var element : canvas.layout().elements()) {
                if (element instanceof CanvasLayout.Image image && image.sprite().startsWith("@animation:")) {
                    var id = image.sprite().substring("@animation:".length());
                    if (body.stream().noneMatch(b -> b instanceof Track t && t.id().equals(id) && t.kind().equals("sprite"))) {
                        throw new IllegalArgumentException("Unknown sprite animation: " + id);
                    }
                }
            }
        }
        var provider = renderers.get(renderer);
        if (provider == null && settings instanceof Presentation.Extension<P>) {
            throw new IllegalArgumentException("Unknown renderer: " + renderer);
        }
        var plan = provider == null ? null : Objects.requireNonNull(provider.compile(settings));
        var template = view.build().withPresentation(settings, plan);
        if (!tracks.isEmpty()) {
            template = template.withAnimations(tracks);
        }
        var refresh = definition.refresh();
        return refresh == null ? template : template.withRefreshPolicy(new RefreshPolicy(
            enumValue(RefreshPolicy.Mode.class, refresh.policy()), Set.copyOf(refresh.watch()),
            Objects.requireNonNullElse(refresh.minIntervalTicks(), 5),
            enumValue(RefreshSafety.class, Objects.requireNonNullElse(refresh.safety(), "owned-only"))));
    }

    private void compileInput(ViewBuilder<P, I> view, Input input) {
        var id = Objects.requireNonNull(input.id(), "Missing input ID");
        var label = text(input.label());
        switch (input) {
            case TextInput field -> {
                int max = Objects.requireNonNullElse(field.maxLength(), 32);
                if (field.initial() instanceof Reference(String context)) {
                    new ViewContent.TextInput(id, Component.empty(), "", max);
                    String key = Objects.requireNonNull(context, "Missing context key");
                    view.input((p, c) -> new ViewContent.TextInput(id, label.build(p, c), Objects.requireNonNullElse(c.get(key, String.class), ""), max));
                } else {
                    var initial = field.initial() instanceof Literal(String value) ? value : "";
                    new ViewContent.TextInput(id, Component.empty(), initial, max);
                    view.input((p, c) -> new ViewContent.TextInput(id, label.build(p, c), initial, max));
                }
            }
            case BooleanInput field -> view.input((p, c) -> new ViewContent.BooleanInput(id, label.build(p, c), Boolean.TRUE.equals(field.initial())));
            case NumberInput field -> {
                float min = field.min(), max = field.max(), step = field.step();
                float initial = Objects.requireNonNullElse(field.initial(), min);
                new ViewContent.NumberInput(id, Component.empty(), min, max, step, initial);
                view.input((p, c) -> new ViewContent.NumberInput(id, label.build(p, c), min, max, step, initial));
            }
            case ChoiceInput field -> {
                var choices = new LinkedHashMap<String, ComponentTemplate<P>>();
                field.options().forEach((key, value) -> choices.put(key, text(value)));
                var initial = field.initial();
                if (!choices.containsKey(initial)) throw new IllegalArgumentException("Unknown initial option: " + initial);
                view.input((p, c) -> {
                    var labels = new LinkedHashMap<String, Component>();
                    choices.forEach((key, value) -> labels.put(key, value.build(p, c)));
                    return new ViewContent.ChoiceInput(id, label.build(p, c), labels, initial);
                });
            }
        }
    }

    private AnimationTrack<P, ?> compileTrack(Track track) {
        return switch (track.kind()) {
            case "text" -> providerTrack(track, frame -> text(frame)::build);
            case "item" -> providerTrack(track, frame -> {
                var item = item(frame);
                return (p, c) -> copy.apply(item.build(p, c));
            });
            case "sprite" -> AnimationTrack.of(template(track, track.frames().stream()
                .map(f -> (String) scalar(f)).toList(), null));
            case "number" -> AnimationTrack.of(template(track, track.frames().stream()
                .map(f -> number(scalar(f))).toList(), (a, b, t) -> Timeline.interpolate(a, b, t, false)));
            default -> throw new IllegalArgumentException("Unknown animation kind: " + track.kind());
        };
    }

    private <T> AnimationTrack<P, T> providerTrack(Track track, Function<Provider, BiFunction<P, Context, T>> compiler) {
        return AnimationTrack.providers(template(track, track.frames().stream().map(compiler).toList(), null));
    }

    private Object scalar(Provider frame) {
        if (frame.type() != null) throw new IllegalArgumentException("Expected scalar animation value");
        return frame.payload().asScalar().value();
    }

    private static double number(Object value) {
        if (!(value instanceof Number n) || !Double.isFinite(n.doubleValue())) {
            throw new IllegalArgumentException("Expected a finite numeric animation value");
        }
        return n.doubleValue();
    }

    private AnimationTemplate.Easing easing(@Nullable String id) {
        var name = Objects.requireNonNullElse(id, "linear");
        var easing = easings.get(name.contains(":") ? name : name.toLowerCase(Locale.ROOT));
        if (easing == null) throw new IllegalArgumentException("Unknown easing: " + id);
        return easing;
    }

    private <T> AnimationTemplate<T> template(Track track, List<T> frames, @Nullable AnimationTemplate.Interpolation<T> interpolation) {
        return new AnimationTemplate<>(new Timeline<>(frames, track.ticksPerFrame(), track.repetitions()),
            track.loop(), easing(track.easing()), interpolation).withLifecycle(!Boolean.FALSE.equals(track.autoStart()),
                enumValue(AnimationTemplate.Scope.class, Objects.requireNonNullElse(track.scope(), "frame")));
    }

    private AnimationTrack<P, Double> compileTween(Tween tween) {
        if (tween.target() != null && downstreamKeys.contains(tween.target())) {
            throw new IllegalArgumentException("Tween target depends on animation output: " + tween.target());
        }
        var template = AnimationTemplate.tween(tween.from(), Objects.requireNonNullElse(tween.to(), tween.from()),
            tween.duration(), easing(tween.easing()),
            (a, b, t) -> Timeline.interpolate(Objects.requireNonNull(a), Objects.requireNonNull(b), t, false))
            .withLifecycle(!Boolean.FALSE.equals(tween.autoStart()),
                enumValue(AnimationTemplate.Scope.class, Objects.requireNonNullElse(tween.scope(), "frame")));
        return tween.target() == null ? AnimationTrack.of(template)
            : AnimationTrack.following(template, (p, c) -> number(c.get(tween.target())));
    }

    @SuppressWarnings("unchecked") // Only an item provider for this compiler can produce the reserved track value.
    private void compileBody(ViewBuilder<P, I> view, Body element) {
        var condition = element.visibleWhen();
        Predicate<Context> visible = condition == null ? context -> true
            : context -> condition.equals().value().equals(context.get(condition.context()));
        if (condition != null) {
            Objects.requireNonNull(condition.context(), "Missing condition context");
            Objects.requireNonNull(condition.equals(), "Missing condition comparison");
        }
        switch (element) {
            case Text line -> {
                var template = text(line.text());
                view.group((p, c) -> visible.test(c) ? List.of(new ViewContent.Text<>(template.build(p, c))) : List.of());
            }
            case ItemBody item -> {
                var template = item(item.item().provider());
                view.group((p, c) -> visible.test(c) ? List.of(new ViewContent.Item<>(copy.apply(template.build(p, c)))) : List.of());
            }
            case Tween ignored -> {}
            case Track track -> {
                var key = "animation." + track.id() + ".value";
                if (track.kind().equals("item")) {
                    view.group((p, c) -> List.of(new ViewContent.Item<>((I) c.get(key))));
                }
                if (track.kind().equals("text")) {
                    view.group((p, c) -> List.of(new ViewContent.Text<>(c.get(key, Component.class))));
                }
            }
            case Animation animation -> {
                var frames = animation.frames().stream().map(this::text).toList();
                var timeline = new Timeline<>(frames, animation.ticksPerFrame(), animation.repetitions());
                view.group((p, c) -> visible.test(c) ? List.of(new ViewContent.Text<>(timeline.at(
                    Objects.requireNonNullElse(c.get("animation.elapsed", Long.class), 0L)).build(p, c))) : List.of());
            }
            case Repeat repeat -> {
                var source = Objects.requireNonNull(repeat.source(), "Missing repeat source");
                var line = text(repeat.text());
                int size = pageSize(repeat);
                view.group((p, c) -> {
                    if (!visible.test(c)) return List.of();
                    if (!(c.get(source) instanceof List<?> data) || data.size() > 65536) {
                        throw new IllegalArgumentException("Invalid repeat source: " + source);
                    }
                    int page = Objects.requireNonNullElse(c.get("page", Integer.class), 0);
                    int start = Math.clamp(page, 0, Math.max(0, (data.size() - 1) / size)) * size;
                    var result = new ArrayList<ViewContent.Body<I>>();
                    for (int i = start; i < Math.min(start + size, data.size()); i++) {
                        var local = c.toBuilder().put("item", data.get(i)).put("index", i).build();
                        result.add(new ViewContent.Text<>(line.build(p, local)));
                    }
                    return result;
                });
            }
            case Include include -> throw new IllegalArgumentException("Fragment requires a bundle: " + include.fragment());
        }
    }

    private static int pageSize(Repeat repeat) {
        int size = Objects.requireNonNullElse(repeat.pageSize(), 1024);
        if (size < 1 || size > 1024) throw new IllegalArgumentException("Invalid page-size");
        return size;
    }

    private static ActionIntent intent(Action action, String requested, boolean hasForm) {
        if (requested != null) {
            var intent = enumValue(ActionIntent.class, requested);
            if (action instanceof Submit && intent != ActionIntent.SUBMIT) {
                throw new IllegalArgumentException("Submit action requires submit intent");
            }
            return intent;
        }
        if (action == Simple.BACK || action == Simple.CLOSE) return ActionIntent.CANCEL;
        return action instanceof Submit || hasForm ? ActionIntent.SUBMIT : ActionIntent.NORMAL;
    }

    private ViewAction<P> action(Action action, List<Body> body, Set<String> targets, int depth, int[] budget) {
        if (depth > 16 || --budget[0] < 0) throw new IllegalArgumentException("Action expansion limit exceeded");
        return switch (action) {
            case Submit submit -> action(submit.action(), body, targets, depth + 1, budget);
            case Sequence sequence -> {
                var steps = sequence.actions().stream().map(step -> action(step, body, targets, depth + 1, budget)).toList();
                yield context -> {
                    var session = context.session();
                    long revision = session.revision();
                    for (var step : steps) {
                        step.execute(context);
                        if (!session.isActive() || session.revision() != revision) {
                            break;
                        }
                    }
                };
            }
            case Playback playback -> {
                if (body.stream().noneMatch(element -> element instanceof Track track && track.id().equals(playback.id())
                    || element instanceof Tween tween && tween.id().equals(playback.id()))) {
                    throw new IllegalArgumentException("Unknown animation: " + playback.id());
                }
                var operation = enumValue(AnimationPlayback.Operation.class, playback.operation());
                var tick = playback.tick();
                if (tick == null ? operation == AnimationPlayback.Operation.SEEK
                    : operation != AnimationPlayback.Operation.SEEK || tick < 0) {
                    throw new IllegalArgumentException("Only seek requires a nonnegative tick");
                }
                yield new AnimationAction<>(playback.id(), operation, Objects.requireNonNullElse(tick, 0L));
            }
            case SetState set -> context -> setScalar(context.session().state(), set.key(), set.value().value());
            case RemoveState remove -> {
                var key = new StateKey<>(remove.key(), Object.class);
                yield context -> context.session().state().remove(key);
            }
            case Push push -> navigation(push.target(), push.context(), targets, true);
            case Replace replace -> navigation(replace.target(), replace.context(), targets, false);
            case Callback callback -> {
                var handler = callbacks.get(callback.id());
                if (handler == null) throw new IllegalArgumentException("Unknown callback: " + callback.id());
                var arguments = callback.arguments();
                yield context -> handler.execute(new ActionContext<>(
                    context.player(), context.session(), context.displayed(), context.inputs(), arguments));
            }
            case Message message -> {
                var template = lexel.parse(message.text());
                yield context -> audience.apply(context.player()).sendMessage(template.build(context.player(), context.displayed()));
            }
            case Sound sound -> {
                var effect = net.kyori.adventure.sound.Sound.sound(Key.key(sound.key()), net.kyori.adventure.sound.Sound.Source.MASTER, 1, 1);
                yield context -> audience.apply(context.player()).playSound(effect);
            }
            case Extension extension -> {
                var provider = actions.get(extension.provider().type());
                if (provider == null) throw new IllegalArgumentException("Unknown action: " + extension.provider().type());
                yield Objects.requireNonNull(provider.apply(extension.provider().payload()));
            }
            case Simple simple -> switch (simple) {
                case BACK -> context -> context.session().back();
                case CLOSE -> new CloseAction<>();
                case REFRESH -> context -> context.session().refresh();
                case NEXT_PAGE, PREVIOUS_PAGE -> pagination(body, simple == Simple.NEXT_PAGE ? 1 : -1);
            };
        };
    }

    private ViewAction<P> navigation(String target, Map<String, Scalar> arguments, Set<String> targets, boolean push) {
        Objects.requireNonNull(target, "Missing navigation target");
        if (targets != null && !targets.contains(target)) throw new IllegalArgumentException("Unknown navigation target: " + target);
        var context = Context.builder();
        arguments.forEach((key, value) -> context.put(key, value.value()));
        var locals = context.build();
        return push ? action -> action.session().push(target, locals) : action -> action.session().replace(target, locals);
    }

    private ViewAction<P> pagination(List<Body> body, int offset) {
        var repeats = body.stream().filter(Repeat.class::isInstance).map(Repeat.class::cast).toList();
        if (repeats.size() != 1) throw new IllegalArgumentException("Pagination requires one repeat body");
        var repeat = repeats.getFirst();
        int size = pageSize(repeat);
        var key = new StateKey<>("page", Integer.class);
        return action -> {
            var session = action.session();
            var data = action.displayed().get(repeat.source(), List.class);
            if (data == null) throw new IllegalArgumentException("Missing repeat source: " + repeat.source());
            int last = Math.max(0, (data.size() - 1) / size);
            int page = Math.clamp(session.locals().get(key).orElse(0), 0, last);
            session.locals().set(key, Math.clamp(page + offset, 0, last));
            session.refresh();
        };
    }

    private static <T> void setTyped(ViewState state, String name, Class<T> type, Object value) {
        state.set(new StateKey<>(name, type), type.cast(value));
    }

    private static void setScalar(ViewState state, String name, Object value) {
        setTyped(state, name, value.getClass(), value);
    }

    private ItemTemplate<P, I> item(Provider ref) {
        var type = Objects.requireNonNullElse(ref.type(), "itemel");
        var provider = items.get(type);
        if (provider == null) throw new IllegalArgumentException("Unknown item provider: " + type);
        return Objects.requireNonNull(provider.apply(ref.payload()));
    }

    private ComponentTemplate<P> text(Provider ref) {
        var type = Objects.requireNonNullElse(ref.type(), "lexel");
        var payload = ref.payload();
        var provider = ref.type() == null ? null : texts.get(type);
        if (provider != null) return Objects.requireNonNull(provider.apply(payload));
        if (type.equals("literal")) {
            var fields = payload.asMapping();
            if (!fields.entries().keySet().equals(Set.of("value"))
                || !(fields.get("value") instanceof YamlScalar scalar) || !(scalar.value() instanceof String value)) {
                throw new IllegalArgumentException("Expected literal text value");
            }
            var component = Component.text(value);
            return (p, c) -> component;
        }
        if (!type.equals("lexel")) throw new IllegalArgumentException("Unknown text provider: " + type);
        return lexel.parse(Objects.requireNonNull(gaml.fromYamlTree(payload, ComponentDefinition.class)));
    }

    private static <E extends Enum<E>> E enumValue(Class<E> type, String value) {
        return Enum.valueOf(type, value.toUpperCase(Locale.ROOT).replace('-', '_'));
    }
}
