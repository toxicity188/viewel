/**
 * Standalone resource-pack compiler, glyph metrics and portable asset output.
 * {@link io.github.toxicity188.viewel.pack.FontMetrics} measures literal component runs
 * with immutable font tables. {@link io.github.toxicity188.viewel.pack.FontReader}
 * resolves trusted pack assets during compilation.
 * Raster and RasterFont convert immutable ARGB snapshots into measured Adventure components.
 * A host contributes the generated font assets once and can reuse them across raster updates.
 *
 * @since 1.0.0
 */
@NotNullByDefault
package io.github.toxicity188.viewel.pack;

import org.jetbrains.annotations.NotNullByDefault;
