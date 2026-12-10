package io.github.toxicity188.viewel.pack;

/** Receives namespaced asset files, without root metadata or shader overrides. */
@FunctionalInterface
public interface PackSink {
    void accept(PackEntry entry);
}
