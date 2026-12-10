package io.github.toxicity188.viewel;

import io.github.toxicity188.gaml.tree.YamlElement;
import io.github.toxicity188.lexel.context.Context;

/** Compiles a detached provider payload once, using the host engines. */
@FunctionalInterface
public interface ActionProvider<P,I> {
    java.util.function.BiConsumer<ViewSession<P>,Context> compile(YamlElement payload, ViewCompileContext<P,I> context);
}
