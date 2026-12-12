/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.demo;

/** Server-owned demo equipment. The balance also identifies the submitted attempt. */
record Enhancement(
    int level,
    int materials,
    Outcome outcome
) {
    enum Outcome {
        READY,
        SUCCESS,
        FAILURE
    }

    static final int COST = 2;
    static final Enhancement INITIAL = new Enhancement(3, 8, Outcome.READY);

    int attack() {
        return 6 + 2 * level;
    }

    Enhancement submit(Enhancement displayed, boolean success) {
        if (!equals(displayed) || materials < COST) return this;
        return new Enhancement(level + (success ? 1 : 0), materials - COST, success ? Outcome.SUCCESS : Outcome.FAILURE);
    }
}
