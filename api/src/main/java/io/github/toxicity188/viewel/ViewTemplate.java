package io.github.toxicity188.viewel;

import io.github.toxicity188.lexel.context.Context;

/** Reusable, side-effect-free logical rendering operation. */
@FunctionalInterface
public interface ViewTemplate<P,I> {
    ViewContent<P,I> render(P player, Context context);
    default RefreshPolicy refreshPolicy() { return RefreshPolicy.DEFAULT; }
    default java.util.Optional<CanvasLayout> canvas() { return java.util.Optional.empty(); }
    default ViewTemplate<P,I> withCanvas(CanvasLayout layout) {
        return withCanvas(layout,java.util.Map.of());
    }
    /** Compiled caption templates are shared by sessions and rendered with the current snapshot. */
    default java.util.Map<String,io.github.toxicity188.lexel.ComponentTemplate<P>> captions() { return java.util.Map.of(); }
    default ViewTemplate<P,I> withCanvas(CanvasLayout layout, java.util.Map<String,io.github.toxicity188.lexel.ComponentTemplate<P>> captions) {
        var labels=java.util.Map.copyOf(captions);
        for(var e:layout.elements()) if(e.kind()==CanvasLayout.Kind.TEXT && e.value()!=null && !e.value().equals("title") && !labels.containsKey(e.value()))
            throw new IllegalArgumentException("Unknown caption "+e.value()+" on "+e.id());
        var source=this;
        var settings=java.util.Optional.of(layout);
        return new ViewTemplate<>() {
            @Override public java.util.Optional<CanvasLayout> canvas() { return settings; }
            @Override public java.util.Map<String,io.github.toxicity188.lexel.ComponentTemplate<P>> captions() { return labels; }
            @Override public RefreshPolicy refreshPolicy() { return source.refreshPolicy(); }
            @Override public ViewContent<P,I> render(P player,Context context) { return source.render(player,context); }
        };
    }
    default ViewTemplate<P,I> withRefreshPolicy(RefreshPolicy policy) {
        java.util.Objects.requireNonNull(policy);
        var source = this;
        return new ViewTemplate<>() {
            @Override public java.util.Optional<CanvasLayout> canvas() { return source.canvas(); }
            @Override public java.util.Map<String,io.github.toxicity188.lexel.ComponentTemplate<P>> captions() { return source.captions(); }
            @Override public RefreshPolicy refreshPolicy() { return policy; }
            @Override public ViewContent<P,I> render(P player, Context context) { return source.render(player,context); }
        };
    }
}
