/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.input;

import java.util.Objects;
import java.util.concurrent.CompletionStage;

/**
 * Opens an external input on the owner thread. Complete exactly once.
 *
 * @param <P> player type
 * @param <T> value type
 * @since 1.0.0
 */
@FunctionalInterface
public interface InputProvider<P, T> {
    /**
     * Opens an input for the session owner on the owner thread.
     *
     * @param player  session owner
     * @param request field identifier and expected result type
     * @return a stage completing once with a terminal result
     * @since 1.0.0
     */
    CompletionStage<Result<T>> open(P player, Request<T> request);

    /**
     * Identifies an external input and its accepted result type.
     *
     * @param id   ID of the requested field
     * @param type class used to validate a submitted result
     * @param <T>  value type
     * @since 1.0.0
     */
    record Request<T>(
        String id,
        Class<T> type
    ) {
        /**
         * Creates an input request with a required identifier and type.
         *
         * @param id   ID of the requested field
         * @param type class used to validate a submitted result
         * @since 1.0.0
         */
        public Request {
            Objects.requireNonNull(id);
            Objects.requireNonNull(type);
        }
    }

    /**
     * The terminal result of an external input request.
     *
     * @param <T> value type
     * @since 1.0.0
     */
    sealed interface Result<T> {
        /**
         * The provider completed with a submitted value.
         *
         * @param value non-null submitted value
         * @param <T>   value type
         * @since 1.0.0
         */
        record Success<T>(
            T value
        ) implements Result<T> {
            /**
             * Creates a successful input result.
             *
             * @param value non-null submitted value
             * @since 1.0.0
             */
            public Success {
                Objects.requireNonNull(value);
            }
        }

        /**
         * The user dismissed the input without a submission.
         *
         * @param <T> value type
         * @since 1.0.0
         */
        record Cancel<T>() implements Result<T> {
        }

        /**
         * The provider could not complete the input.
         *
         * @param cause failure that prevented completion
         * @param <T>   value type
         * @since 1.0.0
         */
        record Failure<T>(
            Throwable cause
        ) implements Result<T> {
            /**
             * Creates a failed input result with its cause.
             *
             * @param cause failure that prevented completion
             * @since 1.0.0
             */
            public Failure {
                Objects.requireNonNull(cause);
            }
        }
    }
}
