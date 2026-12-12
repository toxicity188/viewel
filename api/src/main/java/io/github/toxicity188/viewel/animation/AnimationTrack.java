/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.animation;

import io.github.toxicity188.lexel.context.Context;

import java.util.Objects;
import java.util.function.BiFunction;
import java.util.function.Supplier;

/**
 * A typed render binding which creates independent playback for each owner.
 *
 * @param <P> player type
 * @param <T> resolved value type
 * @since 1.0.0
 */
public final class AnimationTrack<P, T> {
    interface Instance<P, T> {
        AnimationPlayback.Sample<T> sample(P player, Context context, long tick);

        boolean control(AnimationPlayback.Operation operation, long tick, long target);
    }

    private final boolean followsTarget;
    private final AnimationTemplate.Scope scope;
    private final Supplier<Instance<P, T>> factory;

    private AnimationTrack(AnimationTemplate.Scope scope, boolean followsTarget, Supplier<Instance<P, T>> factory) {
        this.scope = scope;
        this.followsTarget = followsTarget;
        this.factory = factory;
    }

    boolean followsTarget() {
        return followsTarget;
    }

    AnimationTemplate.Scope scope() {
        return scope;
    }

    Instance<P, T> open() {
        return factory.get();
    }

    /**
     * Registers directly sampled Java values.
     *
     * @param template reusable timing and values
     * @param <P> player type
     * @param <T> value type
     * @return typed binding
     * @since 1.0.0
     */
    public static <P, T> AnimationTrack<P, T> of(AnimationTemplate<T> template) {
        return bind(template, (value, player, context) -> value);
    }

    /**
     * Binds precompiled providers, evaluating only the selected sample.
     *
     * @param template timing and providers
     * @param <P> player type
     * @param <T> result type
     * @return typed binding
     * @since 1.0.0
     */
    public static <P, T> AnimationTrack<P, T> providers(AnimationTemplate<BiFunction<P, Context, T>> template) {
        return bind(template, BiFunction::apply);
    }

    private interface Resolver<S, P, T> {
        T apply(S source, P player, Context context);
    }

    private static <S, P, T> AnimationTrack<P, T> bind(AnimationTemplate<S> template, Resolver<S, P, T> resolver) {
        return new AnimationTrack<>(template.scope(), false, () -> new Instance<>() {
            final AnimationPlayback<S> playback = template.playback();

            @Override
            public AnimationPlayback.Sample<T> sample(P player, Context context, long tick) {
                return playback.sample(tick).map(source -> Objects.requireNonNull(resolver.apply(source, player, context)));
            }

            @Override
            public boolean control(AnimationPlayback.Operation operation, long tick, long target) {
                return playback.control(operation, tick, target);
            }
        });
    }

    /**
     * Tracks a destination from the host context. A changed destination starts a fresh segment
     * from the value displayed at the current tick. Unchanged targets keep their original timing.
     *
     * @param template tween with initial endpoints, duration and lifecycle
     * @param target pure destination provider
     * @param <P> player type
     * @param <T> value type
     * @return per-owner reactive tween
     * @throws IllegalArgumentException if the template is a keyframe track
     * @since 1.0.0
     */
    public static <P, T> AnimationTrack<P, T> following(AnimationTemplate<T> template, BiFunction<P, Context, T> target) {
        if (template.tweenTicks() == 0) throw new IllegalArgumentException("Expected a tween");
        Objects.requireNonNull(target);
        return new AnimationTrack<>(template.scope(), true, () -> new Instance<>() {
            final AnimationPlayback<T> playback = template.playback();

            @Override
            public AnimationPlayback.Sample<T> sample(P player, Context context, long tick) {
                playback.retarget(Objects.requireNonNull(target.apply(player, context)), tick);
                return playback.sample(tick);
            }

            @Override
            public boolean control(AnimationPlayback.Operation operation, long tick, long targetTick) {
                return playback.control(operation, tick, targetTick);
            }
        });
    }
}
