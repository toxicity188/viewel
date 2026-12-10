package io.github.toxicity188.viewel.provider;

import io.github.toxicity188.gaml.tree.YamlElement;
import io.github.toxicity188.itemel.ItemTemplate;

/**
 * Compiles a detached provider payload once, using the host engines.
 *
 * @param <P> player type
 * @param <I> platform item type
 * @since 1.0.0
 */
@FunctionalInterface
public interface ItemProvider<P, I> {
    /**
     * Compiles an extension item template once for a view declaration.
     *
     * @param payload detached provider-owned YAML payload with the dispatch field removed
     * @param context host engines and provider identifier
     * @return the reusable item template
     * @since 1.0.0
     */
    ItemTemplate<P, I> compile(YamlElement payload, ViewCompileContext<P, I> context);
}
