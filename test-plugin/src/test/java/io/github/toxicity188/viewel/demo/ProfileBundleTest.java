package io.github.toxicity188.viewel.demo;

import io.github.toxicity188.gaml.GamlBuilder;
import io.github.toxicity188.gaml.tree.YamlElement;
import io.github.toxicity188.itemel.ItemDefinition;
import io.github.toxicity188.itemel.ItemelGaml;
import io.github.toxicity188.itemel.ItemTemplate;
import io.github.toxicity188.lexel.ComponentTemplate;
import io.github.toxicity188.lexel.Lexel;
import io.github.toxicity188.lexel.context.Context;
import io.github.toxicity188.viewel.action.ViewAction;
import io.github.toxicity188.viewel.definition.ViewBundle;
import io.github.toxicity188.viewel.definition.ViewelGaml;
import io.github.toxicity188.viewel.internal.ViewCompiler;
import io.github.toxicity188.viewel.render.Renderer;
import io.github.toxicity188.viewel.view.ViewContent;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Function;
import java.util.function.UnaryOperator;

import static org.junit.jupiter.api.Assertions.*;

class ProfileBundleTest {
    @Test
    void packagedViewsCompileInBothLocalesAndCancelIgnoresDraft() throws Exception {
        var binder = ViewelGaml.registerDefinitions(new GamlBuilder()).create();
        try (var reader = new InputStreamReader(Objects.requireNonNull(getClass().getResourceAsStream("/profile.yml")), StandardCharsets.UTF_8)) {
            var bundle = Objects.requireNonNull(binder.fromYaml(reader, ViewBundle.class));
            var lexel = Lexel.<Locale>builder().localeProvider(locale -> locale).create();
            var texts = new HashMap<String, Function<YamlElement, ComponentTemplate<Locale>>>();
            for (var id : List.of("name", "vitals", "attribute", "progress", "frame", "status", "map-position")) {
                texts.put("demo:" + id, _ -> (_, _) -> Component.text(id));
            }
            var items = new HashMap<String, Function<YamlElement, ItemTemplate<Locale, String>>>();
            var itemBinder = ItemelGaml.registerDefinitions(new GamlBuilder()).create();
            items.put("itemel", node -> {
                var definition = itemBinder.fromYamlTree(node, ItemDefinition.class);
                assertNotNull(definition);
                var field = definition.fields().get("material");
                assertNotNull(field);
                String material = field.asScalar().asString();
                return (_, _) -> material;
            });
            for (var id : List.of("head", "equipment")) {
                items.put("demo:" + id, _ -> (_, _) -> id);
            }
            var callbacks = new HashMap<String, ViewAction<Locale>>();
            for (var id : List.of("equip", "save", "load", "fail", "move-marker")) {
                callbacks.put("demo:" + id, _ -> {
                });
            }
            var context = Context.builder().put("nickname", "Tester").put("account", "Tester").put("changesLabel", "0")
                .put("names", List.of("One", "Two")).build();
            var views = new ViewCompiler<>(lexel, texts, Map.of(), items, UnaryOperator.identity(),
                Map.of("container", _ -> _ -> Renderer.Handle.NONE, "anvil", _ -> _ -> Renderer.Handle.NONE),
                callbacks, ignored -> Audience.empty()).compile(bundle);
            for (var entry : views.entrySet()) {
                var template = entry.getValue();
                var en = template.render(Locale.US, context);
                var ko = template.render(Locale.KOREA, context);
                assertNotEquals(en.title(), ko.title(), entry.getKey());
                if (entry.getKey().equals("animation")) {
                    assertEquals(new ViewContent.Item<>("minecraft:emerald"), en.body().get(1));
                    var later = template.render(Locale.KOREA, context.toBuilder().put("animation.elapsed", 100L).build());
                    assertEquals(new ViewContent.Item<>("minecraft:diamond"), later.body().get(1));
                }
                if (entry.getKey().equals("stats")) {
                    assertTrue(template.animations().isEmpty());
                }
                if (entry.getKey().equals("container")) {
                    assertEquals(new ViewContent.Item<>("minecraft:emerald"), en.body().get(5));
                    var later = template.render(Locale.US, context.toBuilder().put("animation.elapsed", 10L).build());
                    assertEquals(new ViewContent.Item<>("minecraft:amethyst_shard"), later.body().get(5));
                }
                if (entry.getKey().equals("equipment")) {
                    assertEquals(6, en.body().stream().filter(ViewContent.Item.class::isInstance).count());
                }
                if (entry.getKey().startsWith("rename")) {
                    assertTrue(en.buttons().getFirst().readsInputs());
                    assertFalse(en.buttons().getLast().readsInputs());
                    assertEquals("Tester", ((ViewContent.TextInput) en.inputs().getFirst()).initial());
                }
            }
        }
    }
}
