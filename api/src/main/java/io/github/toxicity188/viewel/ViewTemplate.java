package io.github.toxicity188.viewel;

import io.github.toxicity188.lexel.context.Context;

/** Reusable, side-effect-free logical rendering operation. */
@FunctionalInterface
public interface ViewTemplate<P,I> {
    ViewContent<P,I> render(P player, Context context);
    default RefreshPolicy refreshPolicy() { return RefreshPolicy.DEFAULT; }
    default ViewTemplate<P,I> withRefreshPolicy(RefreshPolicy policy) {
        java.util.Objects.requireNonNull(policy);
        var source = this;
        return new ViewTemplate<>() {
            @Override public RefreshPolicy refreshPolicy() { return policy; }
            @Override public ViewContent<P,I> render(P player, Context context) { return source.render(player,context); }
        };
    }
}
