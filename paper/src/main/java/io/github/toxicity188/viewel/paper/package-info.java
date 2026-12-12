/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

/**
 * Paper engine bootstrap, native dialogs, Canvas forms, read-only chest presentation,
 * Anvil text input and resource-pack integration.
 *
 * <p>Create and close a {@link PaperViewel} engine with the host plugin's lifecycle.
 * Open and operate sessions on the Paper primary thread or the Folia player's owning region.
 * Native Dialogs and Canvas require full presentations. Owned chest menus can update slots in place.</p>
 *
 * <p>A {@link PaperCanvas} mapping describes glyphs and metrics for the resource-pack revision
 * that the host confirms the player has applied.</p>
 *
 * <p>{@link PaperCanvas.Builder} binds a compiled font and owner-thread item resolver to that revision.</p>
 *
 * @since 1.0.0
 */
package io.github.toxicity188.viewel.paper;
