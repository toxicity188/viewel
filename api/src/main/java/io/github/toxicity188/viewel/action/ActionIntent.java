package io.github.toxicity188.viewel.action;

/** Controls whether the displayed form is validated before executing a button. */
public enum ActionIntent {
    /** Executes without reading the form. */
    NORMAL,
    /** Validates all declared fields before executing. */
    SUBMIT,
    /** Discards unsubmitted input and executes the cancellation action. */
    CANCEL
}