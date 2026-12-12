/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.session;

import io.github.toxicity188.lexel.context.Context;
import io.github.toxicity188.viewel.animation.AnimationKey;
import io.github.toxicity188.viewel.animation.AnimationPlayback;
import io.github.toxicity188.viewel.input.InputProvider;
import io.github.toxicity188.viewel.state.LoadResult;
import io.github.toxicity188.viewel.state.ViewState;
import org.jetbrains.annotations.Unmodifiable;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletionStage;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Owner-thread logical session. Activity does not establish client screen ownership.
 *
 * @param <P> player type
 * @since 1.0.0
 */
public interface ViewSession<P> extends AutoCloseable {
    /**
     * Identifies this logical session across frame changes.
     *
     * @return the session identifier
     * @since 1.0.0
     */
    UUID id();

    /**
     * Resolves the connected player of an active session on the owner thread.
     *
     * @return the connected owner
     * @throws IllegalStateException if the session is inactive, suspended, or accessed outside its owner thread
     * @since 1.0.0
     */
    P player();

    /**
     * Checks whether the engine still tracks this logical session.
     *
     * @return whether this session is current for the owner
     * @since 1.0.0
     */
    boolean isActive();

    /**
     * Checks whether an external input currently suspends the session.
     *
     * @return whether the active session is suspended
     * @since 1.0.0
     */
    boolean isSuspended();

    /**
     * Suspends the current frame for an external input. Stale completions are discarded.
     *
     * @param provider external input provider
     * @param request  field identifier and accepted value type
     * @param receive  owner-thread completion callback
     * @param <T>      value type
     * @throws IllegalStateException if navigation or input is unavailable for this session
     * @since 1.0.0
     */
    <T> void requestInput(
        InputProvider<P, T> provider,
        InputProvider.Request<T> request,
        Consumer<InputProvider.Result<T>> receive
    );

    /**
     * Reads the session's callback generation.
     *
     * @return the current revision
     * @since 1.0.0
     */
    long revision();

    /**
     * Elapsed owner ticks on the active frame, excluding time spent in child frames.
     *
     * @return elapsed ticks on the active frame
     * @since 1.0.0
     */
    long frameTicks();

    /**
     * Takes a snapshot of this session's counters and status.
     *
     * @return the current diagnostics
     * @since 1.0.0
     */
    SessionDiagnostics diagnostics();

    /**
     * Accesses session-wide state on its owner thread.
     *
     * @return the live state shared across frames
     * @since 1.0.0
     */
    ViewState state();

    /**
     * Accesses frame-local state on its owner thread.
     *
     * @return the live state of the current frame
     * @throws IllegalStateException if the frame is unavailable
     * @since 1.0.0
     */
    ViewState locals();

    /**
     * Read-only snapshot of the last validated values for each field on this frame.
     *
     * @return a shallow immutable snapshot of validated input drafts
     * @throws IllegalStateException if the frame is unavailable
     * @since 1.0.0
     */
    @Unmodifiable
    Map<String, Object> inputs();

    /**
     * Observes a caller-owned operation. Delivers loading during this call and a current result
     * on the owner thread. Navigation or a newer load discards stale results.
     *
     * @param operation caller-owned asynchronous operation
     * @param receive   owner-thread handler for loading, success and failure
     * @param <T>       result type
     * @since 1.0.0
     */
    <T> void load(CompletionStage<T> operation, Consumer<LoadResult<T>> receive);

    /**
     * Opens a child view in this session.
     *
     * @param target    registered target in the pinned registry
     * @param arguments initial local values for the child frame
     * @throws IllegalArgumentException if the target is unknown
     * @throws IllegalStateException    if the session cannot navigate or the stack limit is reached
     * @since 1.0.0
     */
    void push(String target, Context arguments);

    /**
     * Opens a child view in this session.
     *
     * @param target registered target in the pinned registry
     * @throws IllegalArgumentException if the target is unknown
     * @throws IllegalStateException    if the session cannot navigate or the stack limit is reached
     * @since 1.0.0
     */
    default void push(String target) {
        push(target, Context.empty());
    }

    /**
     * Replaces the active frame with another registered view.
     *
     * @param target    registered target in the pinned registry
     * @param arguments initial local values for the replacement frame
     * @throws IllegalArgumentException if the target is unknown
     * @throws IllegalStateException    if the session cannot navigate
     * @since 1.0.0
     */
    void replace(String target, Context arguments);

    /**
     * Returns to the parent frame when one is present.
     *
     * @since 1.0.0
     */
    void back();

    /**
     * Requests an immediate reevaluation and presentation subject to the refresh policy.
     *
     * @since 1.0.0
     */
    void refresh();

    /**
     * Samples a named animation from the active frame on the owner thread.
     *
     * @param id declared track ID
     * @return resolved value and timing, or empty when absent
     * @throws IllegalStateException if an owner-thread session is inactive, suspended or accessed from another thread
     * @since 1.0.0
     */
    default Optional<AnimationPlayback.Sample<?>> animation(String id) {
        return Optional.empty();
    }

    /**
     * Reads a checked sample from the active frame.
     *
     * @param key typed animation identifier
     * @param <T> expected value type
     * @return current sample when declared
     * @throws ClassCastException if the resolved value is incompatible with the key's reference type
     * @throws IllegalStateException if an owner-thread session is inactive, suspended or accessed from another thread
     * @since 1.0.0
     */
    default <T> Optional<AnimationPlayback.Sample<T>> animation(AnimationKey<T> key) {
        return animation(key.name()).map(sample -> sample.map(key.type()::cast));
    }

    /**
     * Controls the active instance identified by the key's name on the owner thread.
     *
     * @param key animation identifier
     * @param operation transition
     * @param target seek offset
     * @see #animation(String, AnimationPlayback.Operation, long)
     * @since 1.0.0
     */
    default void animation(AnimationKey<?> key, AnimationPlayback.Operation operation, long target) {
        animation(key.name(), operation, target);
    }

    /**
     * Controls the current frame's animation on the owner thread.
     *
     * @param id declared track ID
     * @param operation requested transition
     * @param target absolute seek offset
     * @throws UnsupportedOperationException if this session has no playback support
     * @throws IllegalArgumentException if the track ID is unknown or the seek offset is negative
     * @throws IllegalStateException if an owner-thread session is inactive, suspended or accessed from another thread
     * @since 1.0.0
     */
    default void animation(String id, AnimationPlayback.Operation operation, long target) {
        throw new UnsupportedOperationException("Session does not support animation");
    }

    /**
     * Registers a one-shot fallback on the active owner thread. Frame navigation does not trigger it.
     * The session and its submissions are inactive before delivery. Callbacks must be short, thread-safe
     * and independent of player, world and live session access. Retirement or shutdown can invoke them
     * synchronously on a non-owner thread. A failing callback does not suppress other registrations.
     *
     * @param callback receives the last committed session snapshot
     * @return an independent cancellation handle
     * @throws IllegalStateException if the session is inactive, suspended or outside its owner thread
     * @throws UnsupportedOperationException if the implementation lacks close notifications
     * @since 1.0.0
     */
    default CloseRegistration onClose(Consumer<CloseContext> callback) {
        return onClose(callback, displayed -> false);
    }

    /**
     * Registers the same fallback as {@link #onClose(Consumer)} and cancels it after the first matching
     * successful presentation. This signals a server send, not client receipt. The pure predicate runs
     * on the owner thread after each send and must not mutate the session. A failure leaves it registered.
     *
     * @param callback  receives the last committed session snapshot
     * @param presented tests the displayed context, including computed values and animation samples
     * @return an independent cancellation handle
     * @throws IllegalStateException if the session is inactive, suspended or outside its owner thread
     * @throws UnsupportedOperationException if the implementation lacks close notifications
     * @since 1.0.0
     */
    default CloseRegistration onClose(Consumer<CloseContext> callback, Predicate<Context> presented) {
        throw new UnsupportedOperationException("Session does not support close notifications");
    }

    /**
     * Ends this logical session and retires its callbacks.
     *
     * @since 1.0.0
     */
    @Override
    void close();
}
