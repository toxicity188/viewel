package io.github.toxicity188.viewel.demo;

import io.github.toxicity188.gaml.GamlBuilder;
import io.github.toxicity188.gaml.tree.YamlElement;
import io.github.toxicity188.itemel.ItemTemplate;
import io.github.toxicity188.lexel.ComponentTemplate;
import io.github.toxicity188.lexel.Lexel;
import io.github.toxicity188.lexel.context.Context;
import io.github.toxicity188.viewel.action.ViewAction;
import io.github.toxicity188.viewel.definition.ViewBundle;
import io.github.toxicity188.viewel.definition.ViewelGaml;
import io.github.toxicity188.viewel.internal.ViewCompiler;
import io.github.toxicity188.viewel.view.ViewContent;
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
            for (var id : List.of("head", "equipment", "frame-item")) {
                items.put("demo:" + id, _ -> (_, _) -> id);
            }
            items.put("itemel", node -> (_, _) -> node.asMapping().get("material").asScalar().asString());
            var callbacks = new HashMap<String, ViewAction<Locale>>();
            for (var id : List.of("equip", "save", "pause", "restart", "stop", "load", "fail", "move-marker")) {
                callbacks.put("demo:" + id, _ -> {
                });
            }
            var context = Context.builder().put("nickname", "Tester").put("account", "Tester").put("changesLabel", "0")
                .put("names", List.of("One", "Two")).build();
            var views = new ViewCompiler<>(lexel, texts, Map.of(), items, UnaryOperator.identity(),
                Map.of("container", _ -> _ -> io.github.toxicity188.viewel.render.Renderer.Handle.NONE, "anvil", _ -> _ -> io.github.toxicity188.viewel.render.Renderer.Handle.NONE), callbacks, ignored -> net.kyori.adventure.audience.Audience.empty()).compile(bundle);
            for (var entry : views.entrySet()) {
                var template = entry.getValue();
                var en = template.render(Locale.US, context);
                var ko = template.render(Locale.KOREA, context);
                assertNotEquals(en.title(), ko.title(), entry.getKey());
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
