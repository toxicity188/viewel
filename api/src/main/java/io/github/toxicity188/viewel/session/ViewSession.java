package io.github.toxicity188.viewel.session;

import io.github.toxicity188.viewel.input.InputProvider;
import io.github.toxicity188.viewel.state.LoadResult;
import io.github.toxicity188.viewel.state.ViewState;

import io.github.toxicity188.lexel.context.Context;
import java.util.UUID;

/** Owner-thread logical session. Activity does not establish client screen ownership. */
public interface ViewSession<P> extends AutoCloseable {
    UUID id();
    /** Resolves the connected player of an active session on the owner thread. */
    P player();
    boolean isActive();
    boolean isSuspended();
    <T> void requestInput(InputProvider<P,T> provider, InputProvider.Request<T> request,
            java.util.function.Consumer<InputProvider.Result<T>> receive);
    long revision();
    /** Elapsed owner ticks on the active frame, excluding time spent in child frames. */
    long frameTicks();
    SessionDiagnostics diagnostics();
    ViewState state();
    ViewState locals();
    /** Read-only snapshot of the last validated values for each field on this frame. */
    java.util.Map<String,Object> inputs();
    /** Observes a caller-owned operation. Navigation or a newer request discards its result. */
    <T> void load(java.util.concurrent.CompletionStage<T> operation, java.util.function.Consumer<LoadResult<T>> receive);
    void push(String target, Context arguments);
    default void push(String target) { push(target, Context.empty()); }
    void replace(String target, Context arguments);
    void back();
    void refresh();
    @Override void close();
}
