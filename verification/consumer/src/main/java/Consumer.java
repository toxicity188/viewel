/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

import io.github.toxicity188.gaml.GamlBuilder;
import io.github.toxicity188.lexel.Lexel;
import io.github.toxicity188.lexel.context.Context;
import io.github.toxicity188.viewel.action.ActionIntent;
import io.github.toxicity188.viewel.animation.AnimationKey;
import io.github.toxicity188.viewel.animation.AnimationTemplate;
import io.github.toxicity188.viewel.definition.ViewBundle;
import io.github.toxicity188.viewel.definition.ViewelGaml;
import io.github.toxicity188.viewel.pack.BitmapFont;
import io.github.toxicity188.viewel.state.ComputedState;
import io.github.toxicity188.viewel.state.StateKey;
import io.github.toxicity188.viewel.view.ViewBuilder;
import io.github.toxicity188.viewel.view.ViewContent;
import net.kyori.adventure.text.Component;

/**
 * Verifies public dependency exposure through the local verification repository.
 *
 * @since 1.0.0
 */
public final class Consumer {
    /**
     * Exercises published API and verifies the relocated adapters on the consumer classpath.
     *
     * @param args unused command-line arguments
     * @throws ClassNotFoundException if a required relocated adapter is missing
     * @since 1.0.0
     */
    public static void main(String[] args) throws ClassNotFoundException {
        var loader = Consumer.class.getClassLoader();
        Class.forName("io.github.toxicity188.viewel.paper.internal.folialib.FoliaLib", false, loader);
        if (loader.getResource("com/tcoded/folialib/FoliaLib.class") != null) throw new AssertionError("Unrelocated FoliaLib");
        Class.forName("io.github.toxicity188.viewel.paper.internal.anvilgui.AnvilGUI", false, loader);
        if (loader.getResource("net/wesjd/anvilgui/AnvilGUI.class") != null) throw new AssertionError("Unrelocated AnvilGUI");
        if (BitmapFont.space(-9).length() != 2) throw new AssertionError("Missing pack compiler");
        var binder = ViewelGaml.registerDefinitions(new GamlBuilder()).create();
        var bundle = binder.fromYaml("config-version: 1\nviews: {profile: {title: Profile}}", ViewBundle.class);
        if (!bundle.views().containsKey("profile")) throw new AssertionError("Missing bundled view");
        var lexel = Lexel.<String>builder().create();
        var key = AnimationKey.decimal("health");
        var output = StateKey.string("display");
        var label = ComputedState.of(output, c -> String.valueOf(c.get(key.valueKey().name())), key.valueKey().name());
        var source = new StringBuilder("gem");
        var view = new ViewBuilder<String, StringBuilder>(lexel.parse("Profile"))
            .text((_, context) -> Component.text(label.compute().apply(context)))
            .text(Component.text("Preview"))
            .itemSnapshot(source, StringBuilder::new)
            .input(new ViewContent.TextInput("name", Component.text("Name"), "", 16))
            .button(Component.text("Close"), ActionIntent.CANCEL, action -> action.session().close())
            .build();
        source.append(" changed");
        var tween = AnimationTemplate.tween(0.0, 100.0, 10, t -> t * t, (a, b, t) -> a + (b - a) * t);
        var animated = view.withAnimation(key, tween);
        var sample = animated.render("player", Context.builder().put("animation.elapsed", 5L).build());
        if (!new ViewContent.Text<>(Component.text("25.0")).equals(sample.body().getFirst())) {
            throw new AssertionError("Incorrect typed tween sample");
        }
        var changed = sample.withTitle(Component.text("Changed")).editBody(body -> body.removeFirst());
        if (sample.body().size() != 3 || changed.body().size() != 2 || changed.inputs().size() != 1) {
            throw new AssertionError("Invalid presentation copy");
        }
        var item = ((ViewContent.Item<StringBuilder>) changed.body().getLast()).value();
        if (!item.toString().equals("gem")) throw new AssertionError("Borrowed source item");
        item.append(" changed");
        var fresh = view.render("player", Context.empty());
        if (!((ViewContent.Item<StringBuilder>) fresh.body().getLast()).value().toString().equals("gem")) {
            throw new AssertionError("Shared rendered item");
        }
        if (fresh.buttons().getFirst().intent() != ActionIntent.CANCEL) {
            throw new AssertionError("Missing cancel intent");
        }
    }
}
