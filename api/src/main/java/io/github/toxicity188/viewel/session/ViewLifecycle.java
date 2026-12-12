/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.session;

/**
 * Owner-thread notification after a committed transition. Hooks must not navigate recursively.
 *
 * @param <P> player type
 * @since 1.0.0
 */
@FunctionalInterface
public interface ViewLifecycle<P> {
    /**
     * The lifecycle transition reported to the host.
     *
     * @since 1.0.0
     */
    enum Event {
        /**
         * A frame was opened.
         *
         * @since 1.0.0
         */
        OPEN,
        /**
         * A frame or session was suspended.
         *
         * @since 1.0.0
         */
        SUSPEND,
        /**
         * A frame or session was resumed.
         *
         * @since 1.0.0
         */
        RESUME,
        /**
         * A frame or session was closed.
         *
         * @since 1.0.0
         */
        CLOSE
    }

    /**
     * The event or operation that caused the lifecycle transition.
     *
     * @since 1.0.0
     */
    enum Reason {
        /**
         * A new logical session opened.
         *
         * @since 1.0.0
         */
        OPEN,
        /**
         * Navigation opened a child frame.
         *
         * @since 1.0.0
         */
        PUSH,
        /**
         * Navigation or a new session replaced the previous view.
         *
         * @since 1.0.0
         */
        REPLACE,
        /**
         * Navigation returned to a parent frame.
         *
         * @since 1.0.0
         */
        BACK,
        /**
         * An external input suspended or resumed the session.
         *
         * @since 1.0.0
         */
        INPUT,
        /**
         * The caller explicitly closed the session.
         *
         * @since 1.0.0
         */
        EXPLICIT,
        /**
         * The owner left the server.
         *
         * @since 1.0.0
         */
        QUIT,
        /**
         * The session reached its lifetime limit.
         *
         * @since 1.0.0
         */
        TIMEOUT,
        /**
         * The engine released its sessions.
         *
         * @since 1.0.0
         */
        ENGINE_CLOSE,
        /**
         * The platform could not send a presentation.
         *
         * @since 1.0.0
         */
        SEND_FAILURE,
        /**
         * The player died.
         *
         * @since 1.0.0
         */
        DEATH,
        /**
         * The player closed a verified screen.
         *
         * @since 1.0.0
         */
        SCREEN_CLOSED,
        /**
         * Another screen replaced a verified screen.
         *
         * @since 1.0.0
         */
        SCREEN_REPLACED,
        /**
         * A renderer lost ownership without a more precise cause.
         *
         * @since 1.0.0
         */
        SCREEN_LOST,
        /**
         * The entity scheduler retired before ordinary cleanup.
         *
         * @since 1.0.0
         */
        SCHEDULER_RETIRED
    }

    /**
     * Receives a notification on the session owner thread.
     *
     * @param session session involved in the transition
     * @param event   transition that occurred
     * @param reason  operation that caused the transition
     * @since 1.0.0
     */
    void changed(ViewSession<P> session, Event event, Reason reason);
}
