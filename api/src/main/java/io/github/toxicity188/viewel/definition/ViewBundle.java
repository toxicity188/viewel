package io.github.toxicity188.viewel.definition;

import io.github.toxicity188.gaml.annotation.YamlNullable;
import io.github.toxicity188.gaml.annotation.SerializedName;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Versioned source bundle. References remain unresolved until engine compilation.
 *
 * @param configVersion schema version, currently 1
 * @param views named view declarations
 * @param fragments named reusable groups
 * @param buttonPresets named reusable buttons
 */
public record ViewBundle(@SerializedName("config-version") Integer configVersion, Map<String,ViewDefinition> views,
                         @YamlNullable Map<String,Fragment> fragments,
                         @SerializedName("button-presets") @YamlNullable Map<String,ViewDefinition.Button> buttonPresets) {
    public ViewBundle {
        if (!Objects.equals(configVersion, 1)) throw new IllegalArgumentException("Expected config-version 1");
        views = ViewDefinition.map(Objects.requireNonNull(views, "Missing views"));
        fragments = ViewDefinition.map(fragments);
        buttonPresets = ViewDefinition.map(buttonPresets);
    }

    /** @param body ordered reusable body declarations */
    public record Fragment(List<ViewDefinition.Body> body) {
        public Fragment { body = List.copyOf(body); }
    }
}
