/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.definition;

import io.github.toxicity188.gaml.annotation.SerializedName;
import io.github.toxicity188.gaml.annotation.YamlNullable;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Versioned source bundle. References remain unresolved until engine compilation.
 *
 * @param configVersion schema version, currently 1
 * @param views         named view declarations
 * @param fragments     named reusable groups
 * @param buttonPresets named reusable buttons
 * @since 1.0.0
 */
public record ViewBundle(
    @SerializedName("config-version") Integer configVersion,
    Map<String, ViewDefinition> views,
    @YamlNullable Map<String, Fragment> fragments,
    @SerializedName("button-presets") @YamlNullable Map<String, ViewDefinition.Button> buttonPresets
) {
    /**
     * Creates a version-one bundle and snapshots its declarations.
     *
     * @param configVersion required schema version, currently 1
     * @param views         required view declarations by ID
     * @param fragments     body fragments by ID, or null for none
     * @param buttonPresets button presets by ID, or null for none
     * @throws IllegalArgumentException if the schema version is not supported
     * @since 1.0.0
     */
    public ViewBundle {
        if (!Objects.equals(configVersion, 1)) throw new IllegalArgumentException("Expected config-version 1");
        views = ViewDefinition.map(Objects.requireNonNull(views, "Missing views"));
        fragments = ViewDefinition.map(fragments);
        buttonPresets = ViewDefinition.map(buttonPresets);
    }

    /**
     * Reusable body declarations in source order.
     *
     * @param body ordered source body entries
     * @since 1.0.0
     */
    public record Fragment(
        List<ViewDefinition.Body> body
    ) {
        /**
         * Snapshots the reusable body declarations.
         *
         * @param body ordered body entries
         * @since 1.0.0
         */
        public Fragment {
            body = List.copyOf(body);
        }
    }
}
