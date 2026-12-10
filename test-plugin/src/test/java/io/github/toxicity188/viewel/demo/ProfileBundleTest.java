package io.github.toxicity188.viewel.demo;

import io.github.toxicity188.gaml.GamlBuilder;
import io.github.toxicity188.gaml.tree.YamlElement;
import io.github.toxicity188.itemel.ItemTemplate;
import io.github.toxicity188.lexel.ComponentTemplate;
import io.github.toxicity188.lexel.Lexel;
import io.github.toxicity188.lexel.context.Context;
import io.github.toxicity188.viewel.*;
import net.kyori.adventure.text.Component;
import org.junit.jupiter.api.Test;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.*;
import static org.junit.jupiter.api.Assertions.*;

class ProfileBundleTest {
    @Test void packagedViewsCompileInBothLocalesAndCancelIgnoresDraft() throws Exception {
        var binder = ViewelGaml.registerDefinitions(new GamlBuilder()).create();
        try (var reader = new InputStreamReader(Objects.requireNonNull(getClass().getResourceAsStream("/profile.yml")),StandardCharsets.UTF_8)) {
            var views = Objects.requireNonNull(binder.fromYaml(reader,ViewBundle.class)).definitions();
            var lexel = Lexel.<Locale>builder().localeProvider(locale -> locale).create();
            var texts = new HashMap<String,Function<YamlElement,ComponentTemplate<Locale>>>();
            for (var id : List.of("name","vitals","attribute","progress","frame","status"))
                texts.put("demo:"+id,node -> (p,c) -> Component.text(id));
            var items = new HashMap<String,Function<YamlElement,ItemTemplate<Locale,String>>>();
            for (var id : List.of("head","equipment","frame-item")) items.put("demo:"+id,node -> (p,c) -> id);
            Map<String,Function<YamlElement,BiConsumer<ViewSession<Locale>,Context>>> actions =
                    Map.of("callback",node -> (s,c) -> {});
            var context = Context.builder().put("nickname","Tester").put("account","Tester").put("changesLabel","0")
                    .put("names",List.of("One","Two")).build();
            for (var entry : views.entrySet()) {
                var template = ViewelGaml.compile(lexel,entry.getValue(),texts,actions,items,UnaryOperator.identity());
                var en = template.render(Locale.US,context);
                var ko = template.render(Locale.KOREA,context);
                assertNotEquals(en.title(),ko.title(),entry.getKey());
                if (entry.getKey().equals("equipment")) assertEquals(6,en.body().stream().filter(ViewContent.Item.class::isInstance).count());
                if (entry.getKey().equals("rename")) {
                    assertTrue(en.buttons().getFirst().readsInputs());
                    assertFalse(en.buttons().getLast().readsInputs());
                    assertEquals("Tester",((ViewContent.TextInput)en.inputs().getFirst()).initial());
                }
            }
        }
    }
}
