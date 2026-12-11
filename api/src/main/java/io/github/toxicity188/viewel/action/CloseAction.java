package io.github.toxicity188.viewel.action;

/**
 * Closes the logical session after a guarded user action. The renderer can also dismiss its screen.
 *
 * @param <P> player type
 * @since 1.0.0
 */
public record CloseAction<P>() implements ViewAction<P> {
    @Override
    public void execute(ActionContext<P> context) {
        context.session().close();
    }
}
