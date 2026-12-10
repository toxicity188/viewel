package io.github.toxicity188.viewel;

import io.github.toxicity188.gaml.tree.YamlMapping;

/** Detached YAML declaration. Each accessor returns an independent deep copy. */
public record ViewDefinition(YamlMapping fields) {
    public ViewDefinition { fields = fields.deepCopy(); }
    @Override public YamlMapping fields() { return fields.deepCopy(); }
}
