package io.github.toxicity188.viewel.pack;

/**
 * Receives namespaced asset files, without root metadata or shader overrides.
 *
 * @since 1.0.0
 */
@FunctionalInterface
public interface PackSink {
    /**
     * Receives a host-owned pack entry.
     *
     * @param entry immutable pack entry
     * @since 1.0.0
     */
    void accept(PackEntry entry);
}
