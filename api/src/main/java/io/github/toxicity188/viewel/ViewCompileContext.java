package io.github.toxicity188.viewel;

import io.github.toxicity188.lexel.Lexel;
import io.github.toxicity188.itemel.Itemel;
import java.util.Objects;

/** Engines retained by the caller and the registered provider identifier. */
public record ViewCompileContext<P,I>(Lexel<P> lexel, Itemel<P,I> itemel, String providerId) {
    public ViewCompileContext { Objects.requireNonNull(lexel); Objects.requireNonNull(itemel); Objects.requireNonNull(providerId); }
}
