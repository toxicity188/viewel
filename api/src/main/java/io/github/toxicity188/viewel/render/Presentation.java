/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.render;

import io.github.toxicity188.gaml.tree.YamlElement;
import io.github.toxicity188.lexel.ComponentTemplate;
import io.github.toxicity188.viewel.layout.CanvasLayout;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Objects;

/**
 * Reusable presentation settings carried by a template.
 *
 * @param <P> player type
 * @since 1.0.0
 */
public sealed interface Presentation<P> permits Presentation.Native, Presentation.Canvas, Presentation.Extension {
    /**
     * Identifies the registered renderer for these settings.
     *
     * @return renderer registry key
     * @since 1.0.0
     */
    String renderer();

    /**
     * Settings for the default native renderer.
     *
     * @param <P> player type
     * @since 1.0.0
     */
    record Native<P>() implements Presentation<P> {
        @Override
        public String renderer() {
            return "native";
        }
    }

    /**
     * Settings for a resource-pack Canvas.
     *
     * @param layout   logical scene
     * @param captions compiled caption templates, copied on construction
     * @param <P>      player type
     * @since 1.0.0
     */
    record Canvas<P>(
        CanvasLayout layout,
        Map<String, ComponentTemplate<P>> captions
    ) implements Presentation<P> {
        /**
         * Validates the layout's caption references and snapshots the compiled captions.
         *
         * @param layout   layout used by the platform renderer
         * @param captions compiled caption templates by caption ID
         * @since 1.0.0
         */
        public Canvas {
            Objects.requireNonNull(layout);
            captions = Map.copyOf(captions);
            for (var element : layout.elements()) {
                if (element instanceof CanvasLayout.Text text && text.source() instanceof CanvasLayout.Caption caption
                    && !caption.key().equals("title") && !captions.containsKey(caption.key())) {
                    throw new IllegalArgumentException("Unknown caption " + caption.key() + " on " + element.id());
                }
            }
        }

        @Override
        public String renderer() {
            return "canvas";
        }
    }

    /**
     * Settings owned by a registered renderer provider.
     *
     * @param renderer registered renderer ID
     * @param payload  optional opaque configuration copied on input and output
     * @param <P>      player type
     * @since 1.0.0
     */
    record Extension<P>(
        String renderer,
        @Nullable YamlElement payload
    ) implements Presentation<P> {
        /**
         * Creates renderer settings with an independent payload snapshot.
         *
         * @param renderer registered renderer ID
         * @param payload  optional opaque configuration copied on input and output
         * @since 1.0.0
         */
        public Extension {
            Objects.requireNonNull(renderer);
            payload = payload == null ? null : payload.deepCopy();
        }

        /**
         * Copies the extension renderer's configuration.
         *
         * @return a detached payload, or null if the view omitted it
         * @since 1.0.0
         */
        @Override
        public @Nullable YamlElement payload() {
            return payload == null ? null : payload.deepCopy();
        }
    }
}
