/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.verification;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Records actual client-side screen assignments and logical pointer coordinates during local tests. */
@Mixin(Gui.class)
abstract class DialogTransitionTrace {
    @Inject(method = "setScreen", at = @At("HEAD"))
    private void beforeScreen(Screen target, CallbackInfo callback) {
        trace("before");
    }

    @Inject(method = "setScreen", at = @At("RETURN"))
    private void afterScreen(Screen target, CallbackInfo callback) {
        trace("after");
    }

    private static void trace(String phase) {
        var client = Minecraft.getInstance();
        var screen = client.gui.screen();
        var mouse = client.mouseHandler;
        var window = client.getWindow();
        org.slf4j.LoggerFactory.getLogger("ViewelTrace").info("transition {} {}#{} x={} y={} grabbed={}",
            phase, screen == null ? "world" : screen.getClass().getSimpleName(), System.identityHashCode(screen),
            mouse.getScaledXPos(window), mouse.getScaledYPos(window), mouse.isMouseGrabbed());
    }
}
