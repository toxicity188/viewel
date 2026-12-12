/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

/**
 * Standalone resource-pack compiler, glyph metrics and portable asset output.
 *
 * <p>{@link ResourcePack} exports assets for a host pack or writes a standalone archive
 * for a specific pack format. The output target describes metadata and optional shader
 * assets. Server runtime compatibility depends on the host integration.</p>
 *
 * <p>{@link FontReader} compiles trusted font data into a {@link FontMetrics} snapshot.
 * {@link RasterFont} turns immutable {@link Raster} pixels into measured components
 * using a row font that the host can reuse across updates.</p>
 *
 * <p>{@link BitmapFont.Compiler} and {@link GuiAnimation} produce assets for {@link ResourcePack.Builder}.</p>
 *
 * @since 1.0.0
 */
@NotNullByDefault
package io.github.toxicity188.viewel.pack;

import org.jetbrains.annotations.NotNullByDefault;
