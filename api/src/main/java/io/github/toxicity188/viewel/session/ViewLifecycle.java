package io.github.toxicity188.viewel.session;

/** Owner-thread notification after a committed transition. Hooks must not navigate recursively. */
@FunctionalInterface
public interface ViewLifecycle<P> {
    enum Event { OPEN, SUSPEND, RESUME, CLOSE }
    enum Reason { OPEN, PUSH, REPLACE, BACK, INPUT, EXPLICIT, QUIT, TIMEOUT, ENGINE_CLOSE, SEND_FAILURE }
    void changed(ViewSession<P> session, Event event, Reason reason);
}
