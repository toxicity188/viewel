package io.github.toxicity188.viewel;

import io.github.toxicity188.gaml.*;
import io.github.toxicity188.gaml.reflect.TypeToken;
import io.github.toxicity188.gaml.tree.YamlNull;
import io.github.toxicity188.lexel.Lexel;
import io.github.toxicity188.lexel.gaml.LexelGaml;
import io.github.toxicity188.lexel.config.ComponentDefinition;
import io.github.toxicity188.lexel.ComponentTemplate;
import io.github.toxicity188.lexel.context.Context;
import io.github.toxicity188.gaml.tree.*;
import java.util.*;
import java.util.function.BiConsumer;
import java.util.function.Function;
import net.kyori.adventure.text.Component;

/** Strict compiler for text bodies and navigation buttons. */
public final class ViewelGaml {
    private ViewelGaml() {}
    private static final Gaml TEXT = LexelGaml.registerDefinitions(new GamlBuilder()).create();

    public static GamlBuilder registerDefinitions(GamlBuilder builder) {
        return builder.registerSerializer(CanvasLayout.class,(value,type,context)->value==null?new YamlNull():CanvasCompiler.encode(value))
                .registerDeserializer(CanvasLayout.class,(node,type,context)->{
                    var scene=node.asMapping().deepCopy();
                    var theme=scene.remove("theme");
                    return CanvasCompiler.compile(scene,theme==null?"rpg":theme.asScalar().asString());
                })
                .registerSerializer(ViewBundle.class, (value,type,context) -> value == null ? new YamlNull() : value.fields())
                .registerDeserializer(ViewBundle.class, (node,type,context) -> new ViewBundle(node.asMapping()))
                .registerSerializer(ViewDefinition.class, (value, type, context) ->
                value == null ? new YamlNull() : value.fields())
                .registerDeserializer(ViewDefinition.class, (node, type, context) -> new ViewDefinition(node.asMapping()));
    }

    public static <P,I> GamlBuilder registerTemplates(GamlBuilder builder, Lexel<P> lexel, TypeToken<ViewTemplate<P,I>> token) {
        return builder.registerDeserializer(token, (node, type, context) -> compile(lexel, new ViewDefinition(node.asMapping())));
    }

    public static <P,I> ViewTemplate<P,I> compile(Lexel<P> lexel, ViewDefinition definition) {
        return compile(lexel, definition, Map.of(), Map.of());
    }

    public static <P,I> ViewTemplate<P,I> compile(Lexel<P> lexel, ViewDefinition definition,
            Map<String,Function<YamlElement,ComponentTemplate<P>>> textProviders,
            Map<String,Function<YamlElement,BiConsumer<ViewSession<P>,Context>>> actionProviders) {
        return compile(lexel, definition, textProviders, actionProviders, Map.of(), java.util.function.UnaryOperator.identity());
    }

    public static <P,I> ViewTemplate<P,I> compile(Lexel<P> lexel, ViewDefinition definition,
            Map<String,Function<YamlElement,ComponentTemplate<P>>> textProviders,
            Map<String,Function<YamlElement,BiConsumer<ViewSession<P>,Context>>> actionProviders,
            Map<String,Function<YamlElement,io.github.toxicity188.itemel.ItemTemplate<P,I>>> itemProviders,
            java.util.function.UnaryOperator<I> copy) {
        var fields = definition.fields();
        check(fields, "title", "body", "buttons", "inputs", "layout", "options", "refresh","renderer","canvas","theme");
        var view = new ViewBuilder<P,I>(text(lexel, require(fields, "title"), textProviders));
        var layout = fields.contains("layout") ? require(fields,"layout").asMapping() : new YamlMapping();
        check(layout,"type","columns");
        var options = fields.contains("options") ? require(fields,"options").asMapping() : new YamlMapping();
        check(options,"can-close-with-escape","pause");
        var kind = layout.contains("type") ? ViewContent.Kind.valueOf(string(layout,"type").toUpperCase(Locale.ROOT).replace('-','_')) : ViewContent.Kind.AUTO;
        view.layout(new ViewContent.Layout(kind,layout.contains("columns") ? require(layout,"columns").asScalar().asInt() : 1,
                !options.contains("can-close-with-escape") || require(options,"can-close-with-escape").asScalar().asBoolean(),
                options.contains("pause") && require(options,"pause").asScalar().asBoolean()));
        var inputIds = new HashSet<String>();
        for (var node : list(fields,"inputs")) {
            var input = node.asMapping();
            var id = string(input,"id");
            if (!inputIds.add(id)) throw new IllegalArgumentException("Duplicate input: " + id);
            var label = text(lexel, require(input,"label"), textProviders);
            var type = string(input,"type");
            if (type.equals("boolean")) {
                check(input,"type","id","label","initial");
                boolean initial = input.contains("initial") && require(input,"initial").asScalar().asBoolean();
                view.input((p,c) -> new ViewContent.BooleanInput(id,label.build(p,c),initial));
                continue;
            }
            if (type.equals("number-range")) {
                check(input,"type","id","label","initial","min","max","step");
                float min = require(input,"min").asScalar().asFloat();
                float max = require(input,"max").asScalar().asFloat();
                float step = require(input,"step").asScalar().asFloat();
                float initial = input.contains("initial") ? require(input,"initial").asScalar().asFloat() : min;
                new ViewContent.NumberInput(id,Component.empty(),min,max,step,initial);
                view.input((p,c) -> new ViewContent.NumberInput(id,label.build(p,c),min,max,step,initial));
                continue;
            }
            if (type.equals("single-option")) {
                check(input,"type","id","label","initial","options");
                var choices = new LinkedHashMap<String,ComponentTemplate<P>>();
                for (var e : require(input,"options").asMapping()) choices.put(e.getKey(),text(lexel,e.getValue(),textProviders));
                var initial = string(input,"initial");
                if (!choices.containsKey(initial)) throw new IllegalArgumentException("Unknown initial option: " + initial);
                view.input((p,c) -> {
                    var labels = new LinkedHashMap<String,Component>();
                    choices.forEach((k,v) -> labels.put(k,v.build(p,c)));
                    return new ViewContent.ChoiceInput(id,label.build(p,c),labels,initial);
                });
                continue;
            }
            if (!type.equals("text")) throw new IllegalArgumentException("Unknown input type: " + type);
            check(input, "type", "id", "label", "initial", "max-length");
            var source = input.get("initial");
            int max = input.contains("max-length") ? require(input,"max-length").asScalar().asInt() : 32;
            if (source instanceof YamlMapping reference) {
                check(reference,"context");
                var key = string(reference,"context");
                view.input((p,c) -> new ViewContent.TextInput(id,label.build(p,c),Objects.requireNonNullElse(c.get(key,String.class),""),max));
                continue;
            }
            var initial = input.contains("initial") ? string(input,"initial") : "";
            new ViewContent.TextInput(id, Component.empty(), initial, max);
            view.input((p,c) -> new ViewContent.TextInput(id, label.build(p,c), initial, max));
        }
        for (var node : list(fields, "body")) {
            var body = node.asMapping();
            java.util.function.Predicate<Context> visible = c -> true;
            var condition = body.remove("visible-when");
            if (condition != null) {
                var predicate = condition.asMapping();
                check(predicate,"context","equals");
                var key = string(predicate,"context");
                var expected = require(predicate,"equals").asScalar().value();
                visible = c -> expected.equals(c.get(key));
            }
            var show = visible;
            if ("animation".equals(string(body,"type"))) {
                check(body,"type","frames","ticks-per-frame","repetitions");
                var frames = list(body,"frames").stream().map(frame -> text(lexel,frame,textProviders)).toList();
                var timeline = new Timeline<>(frames,require(body,"ticks-per-frame").asScalar().asInt(),
                        require(body,"repetitions").asScalar().asInt());
                view.group((p,c) -> show.test(c) ? List.of(new ViewContent.Text<>(timeline.at(
                        Objects.requireNonNullElse(c.get("animation.elapsed",Long.class),0L)).build(p,c))) : List.of());
                continue;
            }
            if ("repeat".equals(string(body,"type"))) {
                check(body,"type","source","text","page-size");
                var source = string(body,"source");
                var line = text(lexel, require(body,"text"),textProviders);
                int size = body.contains("page-size") ? require(body,"page-size").asScalar().asInt() : 1024;
                if (size < 1 || size > 1024) throw new IllegalArgumentException("Invalid page-size");
                view.group((p,c) -> {
                    if (!show.test(c)) return List.of();
                    if (!(c.get(source) instanceof List<?> data) || data.size() > 65536)
                        throw new IllegalArgumentException("Invalid repeat source: " + source);
                    int page = Objects.requireNonNullElse(c.get("page",Integer.class),0);
                    int start = Math.clamp(page,0,Math.max(0,(data.size()-1)/size))*size;
                    var result = new ArrayList<ViewContent.Body<I>>();
                    for (int i=start; i<Math.min(start+size,data.size()); i++) {
                        var local = c.toBuilder().put("item",data.get(i)).put("index",i).build();
                        result.add(new ViewContent.Text<>(line.build(p,local)));
                    }
                    return result;
                });
                continue;
            }
            if ("item".equals(string(body,"type"))) {
                check(body, "type", "item");
                var payload = require(body,"item").asMapping();
                var type = payload.contains("type") ? string(payload,"type") : "itemel";
                payload.remove("type");
                var provider = itemProviders.get(type);
                if (provider == null) throw new IllegalArgumentException("Unknown item provider: " + type);
                var item = Objects.requireNonNull(provider.apply(payload));
                view.group((p,c) -> show.test(c) ? List.of(new ViewContent.Item<>(copy.apply(item.build(p,c)))) : List.of());
                continue;
            }
            check(body, "type", "text");
            if (!"text".equals(string(body, "type"))) throw new IllegalArgumentException("Unknown body type");
            var template = text(lexel, require(body, "text"), textProviders);
            view.group((p,c) -> show.test(c) ? List.of(new ViewContent.Text<>(template.build(p,c))) : List.of());
        }
        for (var node : list(fields, "buttons")) {
            var button = node.asMapping();
            if (button.contains("preset")) {
                check(button, "preset", "label");
                var preset = string(button, "preset");
                BiConsumer<ViewSession<P>,Context> action = switch (preset) {
                    case "back", "close", "refresh" -> navigation(preset);
                    case "next-page", "previous-page" -> pagination(fields,preset);
                    default -> throw new IllegalArgumentException("Unknown preset: " + preset);
                };
                view.button(button.contains("label") ? text(lexel, button.get("label"), textProviders) :
                        (p,c) -> Component.text(preset), action,!preset.equals("back") && !preset.equals("close"));
            } else {
                check(button, "id", "label", "action");
                var action = require(button, "action").asMapping();
                var type = string(action,"type");
                view.button(text(lexel, require(button, "label"), textProviders),
                        type.equals("next-page") || type.equals("previous-page") ? pagination(fields,type) :
                                action(action,actionProviders,0,new int[]{128}));
            }
        }
        var captions=new LinkedHashMap<String,ComponentTemplate<P>>();
        if(fields.contains("renderer") && string(fields,"renderer").equals("canvas")) {
            var scene=require(fields,"canvas").asMapping().deepCopy();
            var labels=scene.remove("captions");
            if(labels!=null) for(var entry:labels.asMapping()) captions.put(entry.getKey(),text(lexel,entry.getValue(),textProviders));
            view.canvas(CanvasCompiler.compile(scene,fields.contains("theme")?string(fields,"theme"):"rpg"),captions);
        } else if(fields.contains("canvas") || fields.contains("theme") || fields.contains("renderer") && !string(fields,"renderer").equals("native"))
            throw new IllegalArgumentException("Invalid renderer configuration");
        var result=view.build();
        if (!fields.contains("refresh")) return result;
        var refresh = require(fields,"refresh").asMapping();
        check(refresh,"policy","watch","min-interval-ticks");
        var mode = RefreshPolicy.Mode.valueOf(string(refresh,"policy").toUpperCase(Locale.ROOT).replace('-','_'));
        var watch = new HashSet<String>();
        for (var key : list(refresh,"watch")) watch.add(key.asScalar().asString());
        return result.withRefreshPolicy(new RefreshPolicy(mode,watch,
                refresh.contains("min-interval-ticks") ? require(refresh,"min-interval-ticks").asScalar().asInt() : 5));
    }
    private static <P> BiConsumer<ViewSession<P>,Context> pagination(YamlMapping fields,String direction) {
        var repeats = list(fields,"body").stream().map(YamlElement::asMapping)
                .filter(body -> string(body,"type").equals("repeat")).toList();
        if (repeats.size() != 1) throw new IllegalArgumentException("Pagination requires one repeat body");
        var repeat = repeats.getFirst();
        var source = string(repeat,"source");
        int size = repeat.contains("page-size") ? require(repeat,"page-size").asScalar().asInt() : 1024;
        var key = new StateKey<>("page",Integer.class);
        return (session,displayed) -> {
            var data = displayed.get(source,List.class);
            if (data == null) throw new IllegalArgumentException("Missing repeat source: " + source);
            int last = Math.max(0,(data.size()-1)/size);
            int page = Math.clamp(session.locals().get(key).orElse(0),0,last);
            session.locals().set(key,Math.clamp(page + (direction.equals("next-page") ? 1 : -1),0,last));
            session.refresh();
        };
    }

    private static <P> BiConsumer<ViewSession<P>,Context> action(YamlMapping fields,
            Map<String,Function<YamlElement,BiConsumer<ViewSession<P>,Context>>> providers, int depth, int[] budget) {
        if (depth > 16 || --budget[0] < 0) throw new IllegalArgumentException("Action expansion limit exceeded");
        var type = string(fields,"type");
        var external = providers.get(type);
        if (external != null) {
            fields.remove("type");
            return Objects.requireNonNull(external.apply(fields));
        }
        switch (type) {
            case "submit" -> {
                check(fields,"type","action");
                return action(require(fields,"action").asMapping(),providers,depth+1,budget);
            }
            case "sequence" -> {
                check(fields,"type","actions");
                var steps = new ArrayList<BiConsumer<ViewSession<P>,Context>>();
                for (var node : require(fields,"actions").asSequence())
                    steps.add(action(node.asMapping(),providers,depth+1,budget));
                return (s,c) -> {
                    long revision = s.revision();
                    for (var step : steps) {
                        step.accept(s,c);
                        if (!s.isActive() || s.revision() != revision) break;
                    }
                };
            }
            case "set-state" -> {
                check(fields,"type","key","value");
                var key = string(fields,"key");
                var value = require(fields,"value").asScalar().value();
                return (s,c) -> setScalar(s.state(),key,value);
            }
            case "remove-state" -> {
                check(fields,"type","key");
                var key = new StateKey<>(string(fields,"key"),Object.class);
                return (s,c) -> s.state().remove(key);
            }
            case "push", "replace" -> {
                check(fields,"type","target","context");
                var target = string(fields,"target");
                var arguments = Context.builder();
                if (fields.contains("context")) for (var e : require(fields,"context").asMapping())
                    arguments.put(e.getKey(),e.getValue().asScalar().value());
                var locals = arguments.build();
                return type.equals("push") ? (s,c) -> s.push(target,locals) : (s,c) -> s.replace(target,locals);
            }
            default -> {
                check(fields,"type");
                return navigation(type);
            }
        }
    }
    private static <T> void setTyped(ViewState state,String name,Class<T> type,Object value) {
        state.set(new StateKey<>(name,type),type.cast(value));
    }
    private static void setScalar(ViewState state,String name,Object value) {
        setTyped(state,name,value.getClass(),value);
    }

    private static <P> BiConsumer<ViewSession<P>,Context> navigation(String type) {
        return switch (type) {
            case "back" -> (s,c) -> s.back();
            case "refresh" -> (s,c) -> s.refresh();
            case "close" -> (s,c) -> s.close();
            default -> throw new IllegalArgumentException("Unknown action: " + type);
        };
    }

    private static List<YamlElement> list(YamlMapping fields, String key) {
        return fields.contains(key) ? require(fields,key).asSequence().elements() : List.of();
    }
    private static YamlElement require(YamlMapping fields, String key) {
        var node = fields.get(key);
        if (node == null) throw new IllegalArgumentException("Missing field: " + key);
        return node;
    }
    private static String string(YamlMapping fields, String key) {
        if (require(fields,key).asScalar().value() instanceof String value) return value;
        throw new IllegalArgumentException("Expected string: " + key);
    }
    private static void check(YamlMapping fields, String... keys) {
        if (!Set.of(keys).containsAll(fields.entries().keySet()))
            throw new IllegalArgumentException("Unexpected fields in " + fields.entries().keySet());
    }

    private static <P> ComponentTemplate<P> text(Lexel<P> lexel, YamlElement node,
            Map<String,Function<YamlElement,ComponentTemplate<P>>> providers) {
        if (node instanceof YamlMapping mapping && mapping.contains("type")) {
            var type = string(mapping,"type");
            mapping.remove("type");
            var provider = providers.get(type);
            if (provider != null) return Objects.requireNonNull(provider.apply(mapping));
            if (type.equals("literal")) {
                check(mapping, "value");
                var constant = Component.text(string(mapping,"value"));
                return (p,c) -> constant;
            }
            if (!type.equals("lexel")) throw new IllegalArgumentException("Unknown text provider: " + type);
        }
        return lexel.parse(Objects.requireNonNull(TEXT.fromYamlTree(node, ComponentDefinition.class)));
    }
}
