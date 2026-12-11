package io.github.toxicity188.viewel.pack;

import java.nio.charset.StandardCharsets;

/** Exact-format overlay for the untextured GUI pipeline in Minecraft 26.4. */
final class FocusBorder {
    static final String DIRECTORY = "viewel_focus_104";
    static final String SHADER = "assets/minecraft/shaders/core/gui.fsh";
    static final String PATH = DIRECTORY + "/" + SHADER;

    private FocusBorder() {
    }

    static boolean conflicts(String path) {
        String asset = path.startsWith("assets/") ? path : path.substring(path.indexOf('/') + 1);
        return !PATH.equals(path) && (SHADER.equals(asset) || "assets/minecraft/shaders/core/gui.vsh".equals(asset));
    }

    static PackEntry shader() {
        return new PackEntry(PATH, """
            #version 330
            #extension GL_ARB_separate_shader_objects : require
            #include <minecraft:dynamictransforms.glsl>

            layout(location = 0) in vec4 vertexColor;
            layout(location = 0) out vec4 fragColor;

            void main() {
                fragColor = vertexColor * ColorModulator;
                if (vertexColor.a == 0.0 || (all(equal(vertexColor, vec4(1.0))) && all(equal(fragColor, vec4(1.0))))) {
                    discard;
                }
            }
            """.getBytes(StandardCharsets.UTF_8));
    }
}
