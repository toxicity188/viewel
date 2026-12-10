package io.github.toxicity188.viewel.render;

import io.github.toxicity188.viewel.view.ViewContent;

import io.github.toxicity188.lexel.context.Context;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * A compiled presentation operation. The engine calls it on the owner thread. A renderer can be shared by sessions.
 *
 * @param <P> player type
 * @param <I> item type
 */
public interface Renderer<P,I> {
    /**
     * Checks whether the current content can be shown. The engine falls back to native when this returns false.
     *
     * @param player current owner
     * @param content logical content to present
     * @return whether presentation is available
     */
    default boolean available(P player, ViewContent<P,I> content) { return true; }

    /**
     * Sends one presentation and prepares its callbacks. Submit only after this method returns.
     *
     * @param request owner-bound presentation request
     * @return handle for resources owned by this presentation
     */
    Handle present(Request<P,I> request);

    /**
     * Resources associated with one presentation. Disposal must be idempotent and must respect screen ownership.
     */
    @FunctionalInterface
    interface Handle {
        /** A presentation with no retained resources or verified screen ownership. */
        Handle NONE = () -> {};

        /** Releases the renderer's resources on the owner thread. */
        void dispose();
    }

    /**
     * Snapshot valid for one presentation revision.
     *
     * @param player owner of this presentation
     * @param sessionId logical session ID
     * @param revision presentation revision
     * @param displayed render context
     * @param content rendered content
     * @param drafts last validated values for the frame, copied on construction
     * @param pack current pack revision and readiness
     * @param submit guarded submission for this revision
     * @param <P> player type
     * @param <I> item type
     */
    record Request<P,I>(P player, UUID sessionId, long revision, Context displayed, ViewContent<P,I> content,
                        Map<String,Object> drafts, PackCapability pack, Submission<P> submit) {
        public Request { drafts = Map.copyOf(drafts); }
    }

    /**
     * Resource pack capability for the owner when this request was created.
     *
     * @param revision expected resource pack revision, or null when none is installed in the engine
     * @param ready whether the owner has applied that revision
     */
    record PackCapability(@Nullable String revision, boolean ready) {}

    /** Routes renderer interactions through the session controller on the owner thread. */
    @FunctionalInterface
    interface Submission<P> {
        /**
         * Attempts to execute one displayed action. Stale, foreign, or blocked callbacks have no effect.
         *
         * @param sender actual actor
         * @param index displayed action index
         * @param fields untrusted values from the renderer
         * @param guard optional visibility or enabled check evaluated against current render context
         */
        void accept(P sender, int index, Map<String,?> fields, @Nullable Predicate<Context> guard);
    }
}