package io.github.toxicity188.viewel.render;

/**
 * Compiles registered presentation settings into a reusable renderer.
 *
 * @param <P> player type
 * @param <I> item type
 */
@FunctionalInterface
public interface RendererProvider<P,I> {
    /**
     * Validates renderer settings without opening a screen.
     *
     * @param settings settings for this renderer
     * @return reusable renderer plan
     * @throws IllegalArgumentException if settings are incompatible
     */
    Renderer<P,I> compile(Presentation<P> settings);
}