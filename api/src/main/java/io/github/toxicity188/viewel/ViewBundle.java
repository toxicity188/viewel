package io.github.toxicity188.viewel;

import io.github.toxicity188.gaml.tree.*;
import java.util.*;

/** Detached version-one bundle. Fragment expansion and preset resolution precede view compilation. */
public record ViewBundle(YamlMapping fields) {
    public ViewBundle { fields = fields.deepCopy(); }
    @Override public YamlMapping fields() { return fields.deepCopy(); }

    public Map<String,ViewDefinition> definitions() {
        if (!Set.of("config-version","views","fragments","button-presets").containsAll(fields.entries().keySet()))
            throw new IllegalArgumentException("Unknown bundle field");
        var version = fields.get("config-version");
        if (version == null || version.asScalar().asInt() != 1) throw new IllegalArgumentException("Expected config-version 1");
        var fragments = mappings("fragments");
        var presets = mappings("button-presets");
        for (var id : fragments.keySet()) {
            var include = new YamlMapping();
            include.put("type",new YamlScalar("include"));
            include.put("fragment",new YamlScalar(id));
            expand(YamlSequence.of(include),fragments,new LinkedHashSet<>(),new YamlSequence(), new int[]{4096});
        }
        for (var id : presets.keySet()) resolve(id,presets,new LinkedHashSet<>());
        var result = new LinkedHashMap<String,ViewDefinition>();
        for (var entry : Objects.requireNonNull(fields.get("views"),"Missing views").asMapping()) {
            var view = entry.getValue().asMapping().deepCopy();
            var body = view.get("body");
            if (body != null) {
                var expanded = new YamlSequence();
                expand(body.asSequence(),fragments,new LinkedHashSet<>(),expanded,new int[]{4096});
                view.put("body",expanded);
            }
            var buttons = view.get("buttons");
            if (buttons != null) {
                var list = new YamlSequence();
                for (var button : buttons.asSequence()) {
                    if (list.size() >= 1024) throw new IllegalArgumentException("Button limit exceeded");
                    list.add(button(button.asMapping(),presets,new LinkedHashSet<>()));
                }
                view.put("buttons",list);
            }
            result.put(entry.getKey(),new ViewDefinition(view));
        }
        return Map.copyOf(result);
    }

    private Map<String,YamlElement> mappings(String key) {
        var node = fields.get(key);
        return node == null ? Map.of() : node.asMapping().entries();
    }
    private static void expand(YamlSequence source, Map<String,YamlElement> fragments, Set<String> path, YamlSequence result, int[] remaining) {
        for (var entry : source) {
            if (--remaining[0] < 0) throw new IllegalArgumentException("Fragment expansion limit exceeded");
            var body = entry.asMapping();
            var type = body.get("type");
            if (type == null || !"include".equals(type.asScalar().value())) {
                if (result.size() >= 1024) throw new IllegalArgumentException("Fragment element limit exceeded");
                result.add(body.deepCopy());
                continue;
            }
            if (!body.entries().keySet().equals(Set.of("type","fragment"))) throw new IllegalArgumentException("Invalid include");
            var id = Objects.requireNonNull(body.get("fragment")).asScalar().asString();
            var fragment = fragments.get(id);
            if (fragment == null || path.size() >= 32 || !path.add(id)) throw new IllegalArgumentException("Invalid fragment: " + id);
            var group = fragment.asMapping();
            if (!group.entries().keySet().equals(Set.of("body"))) throw new IllegalArgumentException("Invalid body fragment: " + id);
            expand(Objects.requireNonNull(group.get("body")).asSequence(),fragments,path,result,remaining);
            path.remove(id);
        }
    }
    private static YamlMapping resolve(String id, Map<String,YamlElement> presets, Set<String> path) {
        if (path.size() >= 32 || !path.add(id)) throw new IllegalArgumentException("Cyclic or deep preset: " + id);
        var result = button(presets.get(id).asMapping(),presets,path);
        path.remove(id);
        return result;
    }
    private static YamlMapping button(YamlMapping source, Map<String,YamlElement> presets, Set<String> path) {
        var preset = source.get("preset");
        if (preset == null || !presets.containsKey(preset.asScalar().asString())) return source.deepCopy();
        if (!Set.of("preset","label").containsAll(source.entries().keySet())) throw new IllegalArgumentException("Invalid preset overrides");
        var result = resolve(preset.asScalar().asString(),presets,path);
        var label = source.get("label");
        if (label != null) result.put("label",label.deepCopy());
        return result;
    }
}
