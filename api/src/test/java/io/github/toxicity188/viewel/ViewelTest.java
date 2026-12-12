/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel;

import io.github.toxicity188.gaml.GamlBuilder;
import io.github.toxicity188.lexel.Lexel;
import io.github.toxicity188.lexel.context.Context;
import io.github.toxicity188.viewel.animation.Timeline;
import io.github.toxicity188.viewel.definition.ViewBundle;
import io.github.toxicity188.viewel.definition.ViewDefinition;
import io.github.toxicity188.viewel.definition.ViewelGaml;
import io.github.toxicity188.viewel.internal.ViewCompiler;
import io.github.toxicity188.viewel.state.ComputedState;
import io.github.toxicity188.viewel.state.StateKey;
import io.github.toxicity188.viewel.state.ViewState;
import io.github.toxicity188.viewel.view.ViewBuilder;
import io.github.toxicity188.viewel.view.ViewContent;
import net.kyori.adventure.text.Component;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class ViewelTest {
    @Test
    void repeatUsesFramePageAndClampsAfterListShrinks() {
        var binder = ViewelGaml.registerDefinitions(new GamlBuilder()).create();
        var def = java.util.Objects.requireNonNull(binder.fromYaml("""
            title: List
            body: [{type: repeat, source: names, text: Entry, page-size: 2}]
            buttons: [{preset: next-page}, {preset: previous-page}]
            """, ViewDefinition.class));
        var view = new ViewCompiler<String, String>(Lexel.<String>builder().create(), java.util.Map.of(), java.util.Map.of(), java.util.Map.of(), java.util.function.UnaryOperator.identity()).compile(def);
        var context = Context.builder().put("names", java.util.List.of(1, 2, 3)).put("page", Integer.MAX_VALUE).build();
        assertEquals(1, view.render("player", context).body().size());
        assertTrue(view.render("player", context.toBuilder().put("names", java.util.List.of()).build()).body().isEmpty());
    }

    @Test
    void providerCompilesOnceAndCannotMutateDeclaration() {
        var binder = ViewelGaml.registerDefinitions(new GamlBuilder()).create();
        var def = java.util.Objects.requireNonNull(binder.fromYaml("title: {type: 'demo:text', value: Title}", ViewDefinition.class));
        var calls = new AtomicInteger();
        var template = new ViewCompiler<String, String>(Lexel.<String>builder().create(), java.util.Map.of("demo:text", node -> {
            calls.incrementAndGet();
            assertFalse(node.asMapping().contains("type"));
            var text = java.util.Objects.requireNonNull(node.asMapping().remove("value")).asScalar().asString();
            return (p, c) -> net.kyori.adventure.text.Component.text(text);
        }), java.util.Map.of(), java.util.Map.of(), java.util.function.UnaryOperator.identity()).compile(def);
        assertEquals(template.render("a", Context.empty()), template.render("b", Context.empty()));
        assertEquals(1, calls.get());
        assertTrue(binder.toYaml(def).contains("demo:text"));
    }

    @Test
    void bundleRejectsFragmentCyclesIncludingUnusedOnes() {
        var gaml = ViewelGaml.registerDefinitions(new GamlBuilder()).create();
        var bundle = java.util.Objects.requireNonNull(gaml.fromYaml("""
            config-version: 1
            views: {}
            fragments:
              loop:
                body: [{type: include, fragment: loop}]
            """, ViewBundle.class));
        assertThrows(IllegalArgumentException.class, () -> new ViewCompiler<String, String>(Lexel.<String>builder().create(), java.util.Map.of(), java.util.Map.of(), java.util.Map.of(), java.util.function.UnaryOperator.identity()).compile(bundle));
    }

    @Test
    void responseValidationRequiresDeclaredTypesAndBounds() {
        var label = net.kyori.adventure.text.Component.text("Input");
        var number = new ViewContent.NumberInput("amount", label, 0, 10, 2, 2);
        assertTrue(number.accepts(10f));
        assertFalse(number.accepts(3f));
        assertFalse(number.accepts(Float.NaN));
        assertFalse(number.accepts("2"));
        var text = new ViewContent.TextInput("name", label, "", 4);
        assertFalse(text.accepts("abcde"));
        assertFalse(text.accepts("a\nb"));
        assertFalse(text.accepts(null));
        var choice = new ViewContent.ChoiceInput("pick", label, java.util.Map.of("a", label), "a");
        assertFalse(choice.accepts("b"));
    }

    @Test
    void itemBodyCopiesBorrowedResult() {
        var borrowed = new StringBuilder("item");
        var template = new ViewBuilder<String, StringBuilder>((p, c) -> net.kyori.adventure.text.Component.empty())
            .item((p, c) -> borrowed, StringBuilder::new).build();
        var content = template.render("player", Context.empty());
        borrowed.append("changed");
        assertEquals("item", ((ViewContent.Item<StringBuilder>) content.body().getFirst()).value().toString());
    }

    @Test
    void timelineSkipsElapsedFramesAndStops() {
        var timeline = new Timeline<>(java.util.List.of("a", "b", "c"), 2, 2);
        assertEquals("b", timeline.at(2));
        assertEquals("a", timeline.at(6));
        assertEquals("c", timeline.at(Long.MAX_VALUE));
        assertEquals(5, Timeline.interpolate(0, 10, 0.5, true));
    }

    @Test
    void computedOrderAndCycles() {
        var a = new StateKey<>("a", Integer.class);
        var b = new StateKey<>("b", Integer.class);
        var first = new ComputedState.Value<>(a, java.util.List.of(), c -> 7);
        var second = new ComputedState.Value<>(b, java.util.List.of("a"), c -> java.util.Objects.requireNonNull(c.get("a", Integer.class)) + 1);
        assertEquals(8, new ComputedState(java.util.List.of(second, first)).evaluate(Context.empty()).get("b"));
        assertThrows(IllegalArgumentException.class, () -> new ComputedState(java.util.List.of(second,
            new ComputedState.Value<>(a, java.util.List.of("b"), c -> 0))));
    }

    @Test
    void batchRollsBackAndCoalesces() {
        var changes = new AtomicInteger();
        var state = new ViewState(Context.empty(), changes::incrementAndGet);
        var key = new StateKey<>("page", Integer.class);
        state.batch(s -> {
            s.set(key, 1);
            s.set(key, 2);
        });
        state.set(key, 2);
        assertEquals(1, changes.get());
        assertThrows(IllegalArgumentException.class, () -> state.batch(s -> {
            s.remove(key);
            throw new IllegalArgumentException();
        }));
        assertEquals(2, state.get(key).orElseThrow());
        assertThrows(ClassCastException.class, () -> state.get(new StateKey<>("page", String.class)));
        assertEquals(1, changes.get());
    }

    @Test
    void declarationRoundTripAndBuilderParity() {
        var gaml = ViewelGaml.registerDefinitions(new GamlBuilder()).create();
        var definition = java.util.Objects.requireNonNull(gaml.fromYaml("title: Hello\nbody: [{type: text, text: World}]", ViewDefinition.class));
        var restored = gaml.fromYaml(gaml.toYaml(definition), ViewDefinition.class);
        var lexel = Lexel.<String>builder().create();
        var expected = new ViewBuilder<String, String>(lexel.parse("Hello")).text(lexel.parse("World")).build();
        assertEquals(expected.render("player", Context.empty()), new ViewCompiler<String, String>(lexel, java.util.Map.of(), java.util.Map.of(), java.util.Map.of(), java.util.function.UnaryOperator.identity()).compile(restored).render("player", Context.empty()));
    }

    @Test
    void fixedDeclarationsKeepTheirSnapshotAndSubmitIntent() {
        var label = Component.text("Save");
        var source = new StringBuilder("original");
        var template = new ViewBuilder<String, StringBuilder>((player, context) -> label)
            .itemSnapshot(source, StringBuilder::new)
            .input(new ViewContent.TextInput("name", label, "", 16))
            .button(label, action -> {})
            .build();
        source.append(" edited");
        var frame = template.render("player", Context.empty());
        assertTrue(frame.buttons().getFirst().readsInputs());
        assertEquals("original", ((ViewContent.Item<StringBuilder>) frame.body().getFirst()).value().toString());
        var copy = frame.withTitle(Component.text("New")).editBody(List::clear);
        assertTrue(copy.body().isEmpty());
        assertEquals(1, frame.body().size());
        assertEquals(frame.inputs(), copy.inputs());
        assertEquals(frame.buttons(), copy.buttons());
    }
}
