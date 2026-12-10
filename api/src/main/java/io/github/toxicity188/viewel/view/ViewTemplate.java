package io.github.toxicity188.viewel.view;

import io.github.toxicity188.lexel.ComponentTemplate;
import io.github.toxicity188.lexel.context.Context;
import io.github.toxicity188.viewel.layout.CanvasLayout;
import io.github.toxicity188.viewel.render.Presentation;
import io.github.toxicity188.viewel.render.Renderer;
import io.github.toxicity188.viewel.session.RefreshPolicy;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Reusable logical rendering operation. Implementations must avoid session and platform side effects.
 *
 * @param <P> player type
 * @param <I> item type
 * @since 1.0.0
 */
@FunctionalInterface
public interface ViewTemplate<P, I> {
    /**
     * Evaluates the view using one detached context snapshot.
     *
     * @param player  render owner
     * @param context render context
     * @return logical content for a renderer
     * @since 1.0.0
     */
    ViewContent<P, I> render(P player, Context context);

    /**
     * Reads the template's logical refresh policy.
     *
     * @return logical refresh policy
     * @since 1.0.0
     */
    default RefreshPolicy refreshPolicy() {
        return RefreshPolicy.DEFAULT;
    }

    /**
     * Reads the template's presentation settings.
     *
     * @return presentation settings
     * @since 1.0.0
     */
    default Presentation<P> presentation() {
        return new Presentation.Native<>();
    }

    /**
     * Looks up the renderer plan attached at compilation.
     *
     * @return renderer compiled by the engine, when present
     * @since 1.0.0
     */
    default Optional<Renderer<P, I>> renderer() {
        return Optional.empty();
    }

    /**
     * Looks up the Canvas layout carried by the template.
     *
     * @return the layout for Canvas presentations
     * @since 1.0.0
     */
    default Optional<CanvasLayout> canvas() {
        return presentation() instanceof Presentation.Canvas<P> canvas ? Optional.of(canvas.layout()) : Optional.empty();
    }

    /**
     * Reads the template's compiled caption bindings.
     *
     * @return compiled Canvas captions
     * @since 1.0.0
     */
    default Map<String, ComponentTemplate<P>> captions() {
        return presentation() instanceof Presentation.Canvas<P> canvas ? canvas.captions() : Map.of();
    }

    /**
     * Creates a template with Canvas settings.
     *
     * @param layout resolved Canvas layout
     * @return a template carrying the supplied Canvas settings
     * @since 1.0.0
     */
    default ViewTemplate<P, I> withCanvas(CanvasLayout layout) {
        return withCanvas(layout, Map.of());
    }

    /**
     * Creates a template with Canvas settings and compiled caption templates.
     *
     * @param layout   resolved Canvas layout
     * @param captions caption templates keyed by caption ID
     * @return a template carrying the supplied Canvas settings
     * @since 1.0.0
     */
    default ViewTemplate<P, I> withCanvas(CanvasLayout layout, Map<String, ComponentTemplate<P>> captions) {
        return withPresentation(new Presentation.Canvas<>(layout, captions), null);
    }

    /**
     * Creates a template with the supplied settings and optional compiled renderer.
     *
     * @param settings presentation settings
     * @param renderer compiled renderer, or null to let the engine resolve the settings
     * @return decorated template
     * @since 1.0.0
     */
    default ViewTemplate<P, I> withPresentation(Presentation<P> settings, @Nullable Renderer<P, I> renderer) {
        return new Configured<>(this, refreshPolicy(), settings, Optional.ofNullable(renderer));
    }

    /**
     * Creates a template with the supplied logical refresh policy.
     *
     * @param policy logical refresh policy
     * @return a template carrying the supplied logical refresh policy
     * @since 1.0.0
     */
    default ViewTemplate<P, I> withRefreshPolicy(RefreshPolicy policy) {
        return new Configured<>(this, policy, presentation(), renderer());
    }

    /**
     * A template decorated with presentation settings and refresh policy.
     *
     * @param source        logical template to delegate to
     * @param refreshPolicy logical refresh policy
     * @param presentation  presentation settings
     * @param renderer      optional compiled renderer plan
     * @param <P>           player type
     * @param <I>           platform item type
     * @since 1.0.0
     */
    record Configured<P, I>(
        ViewTemplate<P, I> source,
        RefreshPolicy refreshPolicy,
        Presentation<P> presentation,
        Optional<Renderer<P, I>> renderer
    ) implements ViewTemplate<P, I> {
        /**
         * Creates a reusable template with explicit presentation and refresh settings.
         *
         * @param source        logical template to delegate to
         * @param refreshPolicy logical refresh policy
         * @param presentation  presentation settings
         * @param renderer      optional compiled renderer plan
         * @since 1.0.0
         */
        public Configured {
            Objects.requireNonNull(source);
            Objects.requireNonNull(refreshPolicy);
            Objects.requireNonNull(presentation);
            Objects.requireNonNull(renderer);
        }

        @Override
        public ViewContent<P, I> render(P player, Context context) {
            return source.render(player, context);
        }
    }
}
