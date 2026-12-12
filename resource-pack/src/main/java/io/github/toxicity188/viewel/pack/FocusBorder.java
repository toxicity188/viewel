/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.pack;

import java.nio.charset.StandardCharsets;

/** Exact-format overlays for the untextured Minecraft GUI pipeline. */
final class FocusBorder {
    static final String SHADER = "assets/minecraft/shaders/core/gui.fsh";

    static String directory(ResourcePack.Target target) {
        return "viewel_focus_" + target.major;
    }

    static String path(ResourcePack.Target target) {
        return directory(target) + "/" + SHADER;
    }

    private static final java.util.Set<String> PATHS = java.util.Arrays.stream(ResourcePack.Target.values())
        .map(FocusBorder::path).collect(java.util.stream.Collectors.toUnmodifiableSet());

    static boolean isOverlay(String path) {
        return PATHS.contains(path);
    }

    private FocusBorder() {
    }

    static boolean conflicts(String path, String selected) {
        String asset = path.startsWith("assets/") ? path : path.substring(path.indexOf('/') + 1);
        return !selected.equals(path) && (SHADER.equals(asset) || "assets/minecraft/shaders/core/gui.vsh".equals(asset));
    }

    static PackEntry shader(ResourcePack.Target target) {
        String uniforms = switch (target) {
            case MC_1_21_6, MC_1_21_7, MC_1_21_8, MC_1_21_9, MC_1_21_10 ->
                "layout(std140) uniform DynamicTransforms { mat4 ModelViewMat; vec4 ColorModulator; vec3 ModelOffset; mat4 TextureMat; float LineWidth; };";
            case MC_1_21_11, MC_26_1, MC_26_1_1, MC_26_1_2, MC_26_2 ->
                "layout(std140) uniform DynamicTransforms { mat4 ModelViewMat; vec4 ColorModulator; vec3 ModelOffset; mat4 TextureMat; };";
            case MC_26_3 ->
                "layout(std140) uniform DynamicTransforms { mat4 ModelViewMat; mat4 TextureMat; vec4 ColorModulator; vec3 ModelOffset; };";
            case MC_26_4 -> "#include <minecraft:dynamictransforms.glsl>";
        };
        String version = target.major <= 64 ? "#version 150\n" : "#version 330\n";
        boolean separate = target == ResourcePack.Target.MC_26_3 || target == ResourcePack.Target.MC_26_4;
        String location = separate ? "layout(location = 0) " : "";
        String source = version + (separate ? "#extension GL_ARB_separate_shader_objects : require\n" : "")
            + uniforms + "\n\n" + location + "in vec4 vertexColor;\n" + location + "out vec4 fragColor;\n" + """

            void main() {
                fragColor = vertexColor * ColorModulator;
                if (vertexColor.a == 0.0 || (all(equal(vertexColor, vec4(1.0))) && all(equal(fragColor, vec4(1.0))))) {
                    discard;
                }
            }
            """;
        return new PackEntry(path(target), source.getBytes(StandardCharsets.UTF_8));
    }
}
