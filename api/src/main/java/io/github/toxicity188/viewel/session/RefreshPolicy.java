package io.github.toxicity188.viewel.session;

import java.util.Set;

/** Controls logical evaluation. Native transmission always requires a host or player request. */
public record RefreshPolicy(Mode mode, Set<String> watch, int intervalTicks) {
    public enum Mode { MANUAL, ON_CHANGE, ON_ACTION, INTERVAL }
    public static final RefreshPolicy DEFAULT = new RefreshPolicy(Mode.ON_CHANGE, Set.of(), 5);
    public RefreshPolicy {
        java.util.Objects.requireNonNull(mode);
        watch = Set.copyOf(watch);
        if (intervalTicks < 5) throw new IllegalArgumentException("Minimum refresh interval is five ticks");
    }
}
