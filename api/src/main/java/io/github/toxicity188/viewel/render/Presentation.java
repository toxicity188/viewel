package io.github.toxicity188.viewel.render;

import io.github.toxicity188.viewel.layout.CanvasLayout;

import io.github.toxicity188.gaml.tree.YamlElement;
import io.github.toxicity188.lexel.ComponentTemplate;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Objects;

/** Reusable presentation settings carried by a template. */
public sealed interface Presentation<P> permits Presentation.Native, Presentation.Canvas, Presentation.Extension {
    /** @return renderer registry key */
    String renderer();

    /** Settings for the default native renderer. */
    record Native<P>() implements Presentation<P> {
        @Override public String renderer() { return "native"; }
    }

    /**
     * Settings for a resource-pack Canvas.
     *
     * @param layout logical scene
     * @param captions compiled caption templates, copied on construction
     * @param <P> player type
     */
    record Canvas<P>(CanvasLayout layout, Map<String,ComponentTemplate<P>> captions) implements Presentation<P> {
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

        @Override public String renderer() { return "canvas"; }
    }

    /**
     * Settings owned by a registered renderer provider.
     *
     * @param renderer renderer registry key
     * @param payload opaque configuration copied on access, or null when omitted
     * @param <P> player type
     */
    record Extension<P>(String renderer, @Nullable YamlElement payload) implements Presentation<P> {
        public Extension {
            Objects.requireNonNull(renderer);
            payload = payload == null ? null : payload.deepCopy();
        }

        @Override public @Nullable YamlElement payload() {
            return payload == null ? null : payload.deepCopy();
        }
    }
}