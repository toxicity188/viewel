package io.github.toxicity188.viewel.input;

import java.util.Objects;
import java.util.concurrent.CompletionStage;

/** Opens an external input on the owner thread. Complete exactly once. */
@FunctionalInterface
public interface InputProvider<P,T> {
    CompletionStage<Result<T>> open(P player, Request<T> request);
    record Request<T>(String id, Class<T> type) {
        public Request { Objects.requireNonNull(id); Objects.requireNonNull(type); }
    }
    sealed interface Result<T> {
        record Success<T>(T value) implements Result<T> { public Success { Objects.requireNonNull(value); } }
        record Cancel<T>() implements Result<T> {}
        record Failure<T>(Throwable cause) implements Result<T> { public Failure { Objects.requireNonNull(cause); } }
    }
}
