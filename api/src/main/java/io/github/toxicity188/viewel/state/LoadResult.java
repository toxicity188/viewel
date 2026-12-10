package io.github.toxicity188.viewel.state;

import java.util.Objects;

/** Owner-thread delivery of a frame-scoped load. */
public sealed interface LoadResult<T> {
    record Loading<T>() implements LoadResult<T> {}
    record Ready<T>(T value) implements LoadResult<T> { public Ready { Objects.requireNonNull(value); } }
    record Error<T>(Throwable cause) implements LoadResult<T> { public Error { Objects.requireNonNull(cause); } }
}
