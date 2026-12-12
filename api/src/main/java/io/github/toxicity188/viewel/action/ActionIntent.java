/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.action;

/**
 * Controls whether the displayed form is validated before executing a button.
 *
 * @since 1.0.0
 */
public enum ActionIntent {
    /**
     * Executes without reading the form.
     *
     * @since 1.0.0
     */
    NORMAL,
    /**
     * Validates all declared fields before executing.
     *
     * @since 1.0.0
     */
    SUBMIT,
    /**
     * Discards unsubmitted input and executes the cancellation action.
     *
     * @since 1.0.0
     */
    CANCEL
}
