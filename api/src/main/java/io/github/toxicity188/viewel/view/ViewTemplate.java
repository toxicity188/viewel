package io.github.toxicity188.viewel.view;

import io.github.toxicity188.viewel.layout.CanvasLayout;
import io.github.toxicity188.viewel.session.RefreshPolicy;

import io.github.toxicity188.lexel.ComponentTemplate;
import io.github.toxicity188.lexel.context.Context;
import io.github.toxicity188.viewel.render.Presentation;
import io.github.toxicity188.viewel.render.Renderer;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Reusable logical rendering operation. Implementations must avoid session and platform side effects.
 *
 * @param <P> player type
 * @param <I> item type
 */
@FunctionalInterface
public interface ViewTemplate<P,I> {
    /**
     * Evaluates the view using one detached context snapshot.
     *
     * @param player render owner
     * @param context render context
     * @return logical content for a renderer
     */
    ViewContent<P,I> render(P player, Context context);

    /** @return logical refresh policy */
    default RefreshPolicy refreshPolicy() { return RefreshPolicy.DEFAULT; }

    /** @return presentation settings */
    default Presentation<P> presentation() { return new Presentation.Native<>(); }

    /** @return renderer compiled by the engine, when present */
    default Optional<Renderer<P,I>> renderer() { return Optional.empty(); }

    /** @return the layout for Canvas presentations */
    default Optional<CanvasLayout> canvas() {
        return presentation() instanceof Presentation.Canvas<P> canvas ? Optional.of(canvas.layout()) : Optional.empty();
    }

    /** @return compiled Canvas captions */
    default Map<String,ComponentTemplate<P>> captions() {
        return presentation() instanceof Presentation.Canvas<P> canvas ? canvas.captions() : Map.of();
    }

    /** Creates a template with Canvas settings. */
    default ViewTemplate<P,I> withCanvas(CanvasLayout layout) {
        return withCanvas(layout, Map.of());
    }

    /** Creates a template with Canvas settings and compiled caption templates. */
    default ViewTemplate<P,I> withCanvas(CanvasLayout layout, Map<String,ComponentTemplate<P>> captions) {
        return withPresentation(new Presentation.Canvas<>(layout, captions), null);
    }

    /**
     * Creates a template with the supplied settings and optional compiled renderer.
     *
     * @param settings presentation settings
     * @param renderer compiled renderer, or null to let the engine resolve the settings
     * @return decorated template
     */
    default ViewTemplate<P,I> withPresentation(Presentation<P> settings, @Nullable Renderer<P,I> renderer) {
        return new Configured<>(this, refreshPolicy(), settings, Optional.ofNullable(renderer));
    }

    /** Creates a template with the supplied logical refresh policy. */
    default ViewTemplate<P,I> withRefreshPolicy(RefreshPolicy policy) {
        return new Configured<>(this, policy, presentation(), renderer());
    }

    /** A template decorated with presentation settings and refresh policy. */
    record Configured<P,I>(ViewTemplate<P,I> source, RefreshPolicy refreshPolicy,
                           Presentation<P> presentation, Optional<Renderer<P,I>> renderer) implements ViewTemplate<P,I> {
        public Configured {
            Objects.requireNonNull(source);
            Objects.requireNonNull(refreshPolicy);
            Objects.requireNonNull(presentation);
            Objects.requireNonNull(renderer);
        }

        @Override public ViewContent<P,I> render(P player, Context context) {
            return source.render(player, context);
        }
    }
}