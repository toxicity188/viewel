/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.demo;

import io.github.toxicity188.lexel.context.Context;
import io.github.toxicity188.viewel.animation.AnimationKey;
import io.github.toxicity188.viewel.animation.AnimationTemplate;
import io.github.toxicity188.viewel.animation.Timeline;
import io.github.toxicity188.viewel.paper.PaperViewel;
import io.github.toxicity188.viewel.render.Renderer;
import io.github.toxicity188.viewel.state.StateKey;
import io.github.toxicity188.viewel.view.ViewContent;
import io.github.toxicity188.viewel.view.ViewTemplate;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Objects;

/** Exercises a tween, title changes, invalid frames and refresh during a deferred click. */
record ContainerProbe(PaperViewel engine) implements Listener {
    private static final StateKey<Boolean> ARMED = StateKey.flag("containerProbe");
    private static final StateKey<Integer> STEP = StateKey.integer("refreshProbe");
    private static final AnimationKey<Double> GAUGE = AnimationKey.decimal("probeGauge");

    static void open(PaperViewel engine, Player player, Context initial) {
        var base = engine.registry().get("container");
        ViewTemplate<Player, ItemStack> probe = (p, ctx) -> {
            var frame = base.renderSampled(p, ctx);
            var step = ctx.get(STEP.name(), Integer.class);
            double gauge = Objects.requireNonNull(ctx.get(GAUGE.valueKey().name(), GAUGE.type()));
            return frame.withTitle(Component.text("Probe " + step)).editBody(body -> {
                body.set(3, new ViewContent.Text<>(Component.text("Gauge " + Math.round(gauge))));
                if (Boolean.FALSE.equals(ctx.get(ARMED.name()))) {
                    body.set(0, new ViewContent.Text<>(Component.text("Rejected candidate")));
                    body.removeLast();
                }
            });
        };
        var tween = AnimationTemplate.tween(0.0, 100.0, 60, AnimationTemplate.Easing.LINEAR,
            (from, to, progress) -> Timeline.interpolate(from, to, progress, false));
        var template = probe.withAnimations(base.animations())
            .withAnimation(GAUGE, tween)
            .withPresentation(base.presentation(), new Wrapper(base.renderer().orElseThrow()));
        var session = engine.open(player, template, initial.toBuilder().put(STEP.name(), 0).build());
        session.locals().set(ARMED, true);
    }

    // An external renderer's handle deliberately has no Paper container implementation type.
    private record Wrapper(Renderer<Player, ItemStack> delegate) implements Renderer<Player, ItemStack> {
        @Override
        public Handle present(Request<Player, ItemStack> request) {
            return new WrappedHandle((OwnedHandle) delegate.present(replay(request)));
        }

        @Override
        public boolean update(OwnedHandle handle, Request<Player, ItemStack> request) {
            return delegate.update(((WrappedHandle) handle).delegate, replay(request));
        }

        private Request<Player, ItemStack> replay(Request<Player, ItemStack> request) {
            return new Request<>(request.player(), request.sessionId(), request.revision(), request.displayed(),
                request.content(), request.drafts(), request.pack(), (actor, index, fields, guard) -> {
                    request.submit().accept(actor, index, fields, guard);
                    request.submit().accept(actor, index, fields, guard);
                });
        }
    }

    private record WrappedHandle(Renderer.OwnedHandle delegate) implements Renderer.OwnedHandle {
        @Override
        public boolean owns() {
            return delegate.owns();
        }

        @Override
        public boolean busy() {
            return delegate.busy();
        }

        @Override
        public void dispose() {
            delegate.dispose();
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void clicked(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        engine.session(player).filter(session -> !session.isSuspended() && session.locals().get(ARMED).orElse(false)).ifPresent(session -> {
            if (event.getRawSlot() == 4) {
                // A later out-of-range slot must leave the original head and action map installed.
                session.locals().set(ARMED, false);
                return;
            } else if (event.getRawSlot() == 27) {
                // The renderer has queued the action. This revision change would previously discard it.
                session.locals().set(STEP, 99);
            } else {
                return;
            }
            session.refresh();
        });
    }
}
