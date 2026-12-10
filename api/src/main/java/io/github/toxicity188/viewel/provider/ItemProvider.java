package io.github.toxicity188.viewel.provider;

import io.github.toxicity188.gaml.tree.YamlElement;
import io.github.toxicity188.itemel.ItemTemplate;

/** Compiles a detached provider payload once, using the host engines. */
@FunctionalInterface
public interface ItemProvider<P,I> {
    ItemTemplate<P,I> compile(YamlElement payload, ViewCompileContext<P,I> context);
}
