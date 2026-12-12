/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.pack;

import java.util.Arrays;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Immutable owned file. A supplier returned by this entry provides fresh bytes.
 *
 * @param path  normalized pack-relative asset path
 * @param bytes asset bytes copied on input and output
 * @since 1.0.0
 */
public record PackEntry(
    String path,
    byte[] bytes
) {
    /**
     * Creates an asset entry and takes an independent copy of its bytes.
     *
     * @param path  normalized pack-relative asset path
     * @param bytes asset bytes copied on input and output
     * @throws IllegalArgumentException if the path is not a normalized asset path
     * @since 1.0.0
     */
    public PackEntry {
        if ((!FocusBorder.isOverlay(path) && !path.matches("assets/[a-z0-9_-]+/(font|textures)/[a-z0-9_./-]+"))
            || path.contains("//") || Arrays.stream(path.split("/", -1)).anyMatch(s -> s.isEmpty() || s.equals(".") || s.equals(".."))) {
            throw new IllegalArgumentException("Invalid asset path: " + path);
        }
        if (Objects.requireNonNull(bytes).length > 8_388_608) throw new IllegalArgumentException("Asset too large");
        bytes = bytes.clone();
    }

    /**
     * Copies the stored asset bytes.
     *
     * @return a fresh array owned by the caller
     * @since 1.0.0
     */
    @Override
    public byte[] bytes() {
        return bytes.clone();
    }

    /**
     * Reads the number of bytes in this entry.
     *
     * @return the byte count
     * @since 1.0.0
     */
    public int expectedSize() {
        return bytes.length;
    }

    /**
     * Creates a repeatable supplier of detached entry bytes.
     *
     * @return a supplier that returns a fresh array on each call
     * @since 1.0.0
     */
    public Supplier<byte[]> supplier() {
        return this::bytes;
    }
}
