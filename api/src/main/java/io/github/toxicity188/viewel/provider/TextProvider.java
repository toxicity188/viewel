package io.github.toxicity188.viewel.provider;

import io.github.toxicity188.gaml.tree.YamlElement;
import io.github.toxicity188.lexel.ComponentTemplate;

/** Compiles a detached provider payload once, using the host engines. */
@FunctionalInterface
public interface TextProvider<P,I> {
    ComponentTemplate<P> compile(YamlElement payload, ViewCompileContext<P,I> context);
}
