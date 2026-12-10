package io.github.toxicity188.viewel.session;

/** Logical owner-thread counters. Counts do not establish client screen visibility. */
public record SessionDiagnostics(long invalidations,long renders,long sends,long revision,boolean active,boolean suspended,String lastError) {}
