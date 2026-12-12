/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.state;

import java.util.Objects;

/**
 * Owner-thread delivery of a frame-scoped load.
 *
 * @param <T> value type
 * @since 1.0.0
 */
public sealed interface LoadResult<T> {
    /**
     * The caller-owned operation has started and remains pending.
     *
     * @param <T> value type
     * @since 1.0.0
     */
    record Loading<T>() implements LoadResult<T> {
    }

    /**
     * The caller-owned operation supplied a value.
     *
     * @param value non-null operation result
     * @param <T>   value type
     * @since 1.0.0
     */
    record Ready<T>(
        T value
    ) implements LoadResult<T> {
        /**
         * Creates a successful result with a non-null value.
         *
         * @param value non-null operation result
         * @since 1.0.0
         */
        public Ready {
            Objects.requireNonNull(value);
        }
    }

    /**
     * The caller-owned operation failed.
     *
     * @param cause failure that prevented completion
     * @param <T>   value type
     * @since 1.0.0
     */
    record Error<T>(
        Throwable cause
    ) implements LoadResult<T> {
        /**
         * Creates a failed result with its cause.
         *
         * @param cause failure that prevented completion
         * @since 1.0.0
         */
        public Error {
            Objects.requireNonNull(cause);
        }
    }
}
