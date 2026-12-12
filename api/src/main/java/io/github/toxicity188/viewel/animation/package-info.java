/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

/**
 * Typed keyframe and tween templates, extensible easing, frame- or session-owned playback,
 * and render bindings that publish one sample per track.
 *
 * <p>Templates can be shared. Access a session's mutable playback on its owner thread.
 * Player-specific bindings use the same pre-animation context snapshot for all tracks.</p>
 *
 * <p>Use {@link AnimationKey#valueKey()} to name a typed sample dependency in a render context.</p>
 *
 * @since 1.0.0
 */
package io.github.toxicity188.viewel.animation;
