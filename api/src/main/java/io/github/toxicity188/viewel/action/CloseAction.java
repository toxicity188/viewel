package io.github.toxicity188.viewel.action;

/** Explicit close button. A renderer can dismiss its screen during this guarded interaction. */
public record CloseAction<P>() implements ViewAction<P> {
    @Override
    public void execute(ActionContext<P> context) {
        context.session().close();
    }
}
