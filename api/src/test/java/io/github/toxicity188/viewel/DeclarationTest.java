/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel;

import io.github.toxicity188.gaml.GamlBuilder;
import io.github.toxicity188.gaml.reflect.TypeToken;
import io.github.toxicity188.lexel.Lexel;
import io.github.toxicity188.lexel.context.Context;
import io.github.toxicity188.viewel.action.ActionIntent;
import io.github.toxicity188.viewel.definition.ViewBundle;
import io.github.toxicity188.viewel.definition.ViewDefinition;
import io.github.toxicity188.viewel.definition.ViewelGaml;
import io.github.toxicity188.viewel.internal.ViewCompiler;
import io.github.toxicity188.viewel.render.Presentation;
import io.github.toxicity188.viewel.render.Renderer;
import io.github.toxicity188.viewel.view.ViewContent;
import io.github.toxicity188.viewel.view.ViewTemplate;
import net.kyori.adventure.audience.Audience;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.UnaryOperator;

import static org.junit.jupiter.api.Assertions.*;

public final class DeclarationTest {
    public record Settings<T>(
        T value
    ) {
    }

    @Test
    void strictBindingPreservesDefaultsFalseZeroAndNestedVariants() {
        var binder = ViewelGaml.registerDefinitions(new GamlBuilder()).create();
        var yaml = """
            title: Title
            options: {can-close-with-escape: false, pause: false}
            inputs:
              - {type: text, id: name, label: Name, initial: null}
              - {type: boolean, id: show, label: Show, initial: false}
              - {type: number-range, id: amount, label: Amount, min: -1, max: 1, step: 1, initial: 0}
            buttons:
              - label: Send
                action: {type: submit, action: {type: sequence, actions: [{type: refresh}]}}
              - {label: Close, action: {type: close}}
              - {label: Skip, intent: normal, action: {type: refresh}}
            """;
        var first = binder.fromYaml(yaml, ViewDefinition.class);
        var second = binder.fromYaml(binder.toYaml(first), ViewDefinition.class);
        var content = compiler().compile(second).render("owner", Context.empty());
        assertFalse(content.layout().escape());
        assertFalse(content.layout().pause());
        assertEquals(32, ((ViewContent.TextInput) content.inputs().getFirst()).maxLength());
        assertFalse(((ViewContent.BooleanInput) content.inputs().get(1)).initial());
        assertEquals(0f, ((ViewContent.NumberInput) content.inputs().get(2)).initial());
        assertEquals(List.of(ActionIntent.SUBMIT, ActionIntent.CANCEL, ActionIntent.NORMAL),
            content.buttons().stream().map(ViewContent.Button::intent).toList());
        var failure = assertThrows(RuntimeException.class, () -> binder.fromYaml(
            yaml.replace("initial: false", "unrecognized: false"), ViewDefinition.class));
        assertTrue(failure.getMessage().contains("$.inputs[1]"));
        assertThrows(RuntimeException.class, () -> binder.fromYaml("title: null", ViewDefinition.class));
    }

    @Test
    void rejectsNonScalarLiteralTextWithSchemaError() {
        var binder = ViewelGaml.registerDefinitions(new GamlBuilder()).create();
        var definition = binder.fromYaml("title: {type: literal, value: [Invalid]}", ViewDefinition.class);
        assertNotNull(definition);
        var failure = assertThrows(IllegalArgumentException.class, () -> compiler().compile(definition));
        assertEquals("Expected literal text value", failure.getMessage());
    }

    @Test
    void exactTemplateAdapterCompilesCustomRendererAndGenericPayload() {
        var count = new AtomicInteger();
        var releases = new AtomicInteger();
        var settings = new TypeToken<Settings<List<String>>>() {
        };
        var binder = new GamlBuilder().failOnUnknownProperties().create();
        Renderer<String, String> plan = request -> releases::incrementAndGet;
        var compiler = new ViewCompiler<String, String>(Lexel.<String>builder().create(), Map.of(), Map.of(),
            Map.of(), UnaryOperator.identity(), Map.of("demo:compact", source -> {
            count.incrementAndGet();
            var config = (Presentation.Extension<String>) source;
            var payload = config.payload();
            assertNotNull(payload);
            var decoded = binder.fromYamlTree(payload, settings);
            assertNotNull(decoded);
            assertEquals(List.of("one", "two"), decoded.value());
            payload.asMapping().remove("value");
            var original = config.payload();
            assertNotNull(original);
            assertTrue(original.asMapping().contains("value"));
            return plan;
        }), Map.of(), ignored -> Audience.empty());
        var token = new TypeToken<ViewTemplate<String, String>>() {
        };
        var declarationBinder = ViewelGaml.registerTemplates(ViewelGaml.registerDefinitions(new GamlBuilder()),
            compiler::compile, token).create();
        var template = declarationBinder.fromYaml("""
            title: Compact
            renderer: demo:compact
            renderer-options:
              value: [one, two]
            """, token);
        assertNotNull(template);
        assertEquals(1, count.get());
        assertSame(plan, template.renderer().orElseThrow());
        var context = Context.empty();
        var request = new Renderer.Request<>("owner", java.util.UUID.randomUUID(), 1, context,
            template.render("owner", context), Map.of(), new Renderer.PackCapability(null, false),
            (actor, index, fields, guard) -> fail("Unexpected submission"));
        plan.present(request).dispose();
        assertEquals(1, releases.get());
        assertThrows(IllegalArgumentException.class, () -> compiler.compile(declarationBinder.fromYaml(
            "title: Unknown\nrenderer: demo:missing", ViewDefinition.class)));
    }

    @Test
    void candidateRejectsCyclesAndNestedUnknownNavigationTargets() {
        var binder = ViewelGaml.registerDefinitions(new GamlBuilder()).create();
        var cycle = binder.fromYaml("""
            config-version: 1
            views: {}
            button-presets:
              first: {preset: second}
              second: {preset: first}
            """, ViewBundle.class);
        assertNotNull(cycle);
        assertThrows(IllegalArgumentException.class, () -> compiler().compile(cycle));
        var invalid = binder.fromYaml("""
            config-version: 1
            views:
              profile:
                title: Profile
                buttons:
                  - label: Open
                    action: {type: sequence, actions: [{type: push, target: missing}]}
            """, ViewBundle.class);
        assertNotNull(invalid);
        assertThrows(IllegalArgumentException.class, () -> compiler().compile(invalid));
    }

    @Test
    void alternateCanvasThemeKeepsTypedAndOrderedProjection() {
        var binder = ViewelGaml.registerDefinitions(new GamlBuilder()).create();
        var definition = binder.fromYaml("""
            title: Scene
            renderer: canvas
            theme: alternate
            canvas:
              width: 64
              height: 18
              elements:
                - {type: text, index: 1}
                - {type: button, index: 0, y: 9, visible: shown, enabled: enabled}
            """, ViewDefinition.class);
        var template = compiler().compile(binder.fromYaml(binder.toYaml(definition), ViewDefinition.class));
        var layout = template.canvas().orElseThrow();
        assertEquals("alternate", layout.theme());
        var text = assertInstanceOf(io.github.toxicity188.viewel.layout.CanvasLayout.Text.class, layout.elements().getFirst());
        assertEquals(new io.github.toxicity188.viewel.layout.CanvasLayout.BodyText(1), text.source());
        var action = assertInstanceOf(io.github.toxicity188.viewel.layout.CanvasLayout.Action.class, layout.elements().getLast());
        assertFalse(action.active(Context.builder().put("shown", true).build()));
        assertTrue(action.active(Context.builder().put("shown", true).put("enabled", true).build()));
    }

    private static ViewCompiler<String, String> compiler() {
        return new ViewCompiler<>(Lexel.<String>builder().create(), Map.of(), Map.of(), Map.of(), UnaryOperator.identity());
    }
}
