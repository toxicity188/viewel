/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.render;

import io.github.toxicity188.lexel.context.Context;
import io.github.toxicity188.viewel.view.ViewContent;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * A compiled presentation operation. The engine calls it on the owner thread. A renderer can be shared by sessions.
 *
 * @param <P> player type
 * @param <I> item type
 * @since 1.0.0
 */
public interface Renderer<P, I> {
    /**
     * Checks whether the current content can be shown. The engine falls back to native when this returns false.
     *
     * @param player  current owner
     * @param content logical content to present
     * @return whether presentation is available
     * @since 1.0.0
     */
    default boolean available(P player, ViewContent<P, I> content) {
        return true;
    }

    /**
     * Sends one presentation and prepares its callbacks. Submit on the owner thread after this method returns.
     *
     * @param request owner-bound presentation request
     * @return handle for resources owned by this presentation
     * @since 1.0.0
     */
    Handle present(Request<P, I> request);

    /**
     * Applies a new revision to an owned handle previously returned by this renderer for the same frame.
     * Runs on the owner thread. Prepare the entire candidate before changing the display or its callbacks.
     * On failure, leave the previous revision usable. Return false before mutation to request a new presentation.
     *
     * @param handle still-owned presentation
     * @param request next display and callback revision
     * @return true when the existing handle accepted the complete revision
     * @since 1.0.0
     */
    default boolean update(OwnedHandle handle, Request<P, I> request) {
        return false;
    }

    /**
     * Opts a presentation into owner-thread refreshes while its platform screen is verifiably open.
     * Navigation and disposal can still retire a busy handle.
     *
     * @since 1.0.0
     */
    interface OwnedHandle extends Handle {
        /**
         * Checks ownership of the currently visible platform screen.
         *
         * @return true while this handle owns that screen
         * @since 1.0.0
         */
        boolean owns();

        /**
         * Lets a short, deferred interaction finish against its displayed revision before refreshing.
         *
         * @return true while an interaction needs the current display to remain stable
         * @since 1.0.0
         */
        default boolean busy() {
            return false;
        }

        /**
         * Selects whether a consumed action should rearm callbacks on the same frame.
         * The view's on-action policy may also request a refresh.
         *
         * @return true to refresh after an action that leaves this revision consumed
         * @since 1.0.0
         */
        default boolean refreshAfterAction() {
            return true;
        }
    }

    /**
     * Resources associated with one presentation. Disposal must be idempotent and must respect screen ownership.
     *
     * @since 1.0.0
     */
    @FunctionalInterface
    interface Handle {
        /**
         * A presentation with no retained resources or verified screen ownership.
         *
         * @since 1.0.0
         */
        Handle NONE = () -> {
        };

        /**
         * Releases the renderer's resources on the owner thread.
         *
         * @since 1.0.0
         */
        void dispose();

        /**
         * Reports whether the renderer still owns an active editing operation.
         * The engine checks this on the player's owner thread before replacing the presentation.
         *
         * @return whether replacement would interrupt an active edit
         * @since 1.0.0
         */
        default boolean editing() {
            return false;
        }
    }

    /**
     * Snapshot for one presentation revision. The session controller rejects submissions after the revision is retired.
     *
     * @param player    owner of this presentation
     * @param sessionId logical session ID
     * @param revision  presentation revision
     * @param displayed render context
     * @param content   rendered content
     * @param drafts    last validated values for the frame, copied on construction
     * @param pack      current pack revision and readiness
     * @param submit    guarded submission for this revision
     * @param <P>       player type
     * @param <I>       item type
     * @since 1.0.0
     */
    record Request<P, I>(
        P player,
        UUID sessionId,
        long revision,
        Context displayed,
        ViewContent<P, I> content,
        Map<String, Object> drafts,
        PackCapability pack,
        Submission<P> submit
    ) {
        /**
         * Captures one display request and snapshots its input drafts.
         *
         * @param player    session owner
         * @param revision  callback generation
         * @param content   logical content evaluated for this presentation
         * @param pack      current pack revision and readiness
         * @param sessionId owner session identifier
         * @param displayed displayed context snapshot
         * @param drafts    last accepted field values in the frame
         * @param submit    guarded callback for this displayed revision
         * @since 1.0.0
         */
        public Request {
            drafts = Map.copyOf(drafts);
        }
    }

    /**
     * Resource pack capability for the owner when this request was created.
     *
     * @param revision expected resource pack revision, or null when none is installed in the engine
     * @param ready    whether the owner has applied that revision
     * @since 1.0.0
     */
    record PackCapability(
        @Nullable String revision,
        boolean ready
    ) {
    }

    /**
     * Routes renderer interactions through the session controller on the owner thread.
     *
     * @param <P> player type
     * @since 1.0.0
     */
    @FunctionalInterface
    interface Submission<P> {
        /**
         * Attempts to execute one displayed action. Stale, foreign, or blocked callbacks have no effect.
         *
         * @param sender actual actor
         * @param index  displayed action index
         * @param fields untrusted values from the renderer
         * @param guard  optional visibility or enabled check evaluated against current render context
         * @since 1.0.0
         */
        void accept(P sender, int index, Map<String, ?> fields, @Nullable Predicate<Context> guard);
    }
}
