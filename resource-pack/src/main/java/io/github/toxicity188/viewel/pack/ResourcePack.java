/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.pack;

import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Unmodifiable;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Bounded asset snapshot. Standalone archives include target metadata; merge exports only emit assets.
 *
 * @since 1.0.0
 */
public final class ResourcePack {
    /**
     * Controls how a merge handles matching pack paths.
     *
     * @since 1.0.0
     */
    public enum Collision {
        /**
         * Rejects a path present in both inputs.
         *
         * @since 1.0.0
         */
        FAIL,
        /**
         * Keeps the host entry on a collision.
         *
         * @since 1.0.0
         */
        KEEP,
        /**
         * Uses the Viewel entry on a collision.
         *
         * @since 1.0.0
         */
        REPLACE,
        /**
         * Keeps shared assets only when the complete bytes match.
         *
         * @since 1.0.0
         */
        IDENTICAL
    }

    /**
     * Minecraft client versions with verified standalone pack metadata.
     *
     * @since 1.0.0
     */
    public enum Target {
        /**
         * Minecraft 1.21.6.
         *
         * @since 1.0.0
         */
        MC_1_21_6("1.21.6", 63, 0),
        /**
         * Minecraft 1.21.7.
         *
         * @since 1.0.0
         */
        MC_1_21_7("1.21.7", 64, 0),
        /**
         * Minecraft 1.21.8.
         *
         * @since 1.0.0
         */
        MC_1_21_8("1.21.8", 64, 0),
        /**
         * Minecraft 1.21.9.
         *
         * @since 1.0.0
         */
        MC_1_21_9("1.21.9", 69, 0),
        /**
         * Minecraft 1.21.10.
         *
         * @since 1.0.0
         */
        MC_1_21_10("1.21.10", 69, 0),
        /**
         * Minecraft 1.21.11.
         *
         * @since 1.0.0
         */
        MC_1_21_11("1.21.11", 75, 0),
        /**
         * Minecraft 26.1.
         *
         * @since 1.0.0
         */
        MC_26_1("26.1", 84, 0),
        /**
         * Minecraft 26.1.1.
         *
         * @since 1.0.0
         */
        MC_26_1_1("26.1.1", 84, 0),
        /**
         * Minecraft 26.1.2.
         *
         * @since 1.0.0
         */
        MC_26_1_2("26.1.2", 84, 0),
        /**
         * Minecraft 26.2.
         *
         * @since 1.0.0
         */
        MC_26_2("26.2", 88, 0),
        /**
         * Minecraft 26.3.
         *
         * @since 1.0.0
         */
        MC_26_3("26.3", 97, 1),
        /**
         * Minecraft 26.4.
         *
         * @since 1.0.0
         */
        MC_26_4("26.4", 104, 0);

        private final String version;
        final int major;
        private final int minor;

        Target(String version, int major, int minor) {
            this.version = version;
            this.major = major;
            this.minor = minor;
        }

        /**
         * Looks up an exact Minecraft release identifier.
         *
         * @param version release identifier, such as "1.21.8"
         * @return the corresponding target, or empty for an unknown identifier
         * @since 1.0.0
         */
        public static Optional<Target> find(String version) {
            return Arrays.stream(values()).filter(target -> target.version.equals(version)).findFirst();
        }
    }

    /**
     * Controls the idle warning sprite for all dialogs while the pack is active.
     *
     * @since 1.0.0
     */
    public enum DialogWarning {
        /**
         * Contributes no override. This is the default.
         *
         * @since 1.0.0
         */
        SHOW,

        /**
         * Hides the idle sprite. The warning and disconnect controls become harder to discover.
         * Hover and keyboard focus still use the vanilla highlighted sprite.
         *
         * @since 1.0.0
         */
        HIDE
    }

    private final NavigableMap<String, PackEntry> files;

    /**
     * Optionally contributes a transparent idle sprite for every Minecraft dialog, including
     * those outside Viewel. The client owns the button, tooltip, warning screen and disconnect
     * action. Other packs may override the highlighted sprite independently.
     *
     * @param policy idle visibility policy
     * @return this pack for SHOW, or a new pack with the idle override for HIDE
     * @throws IllegalArgumentException if HIDE would duplicate an asset or exceed pack limits
     * @throws IOException if the PNG cannot be encoded
     * @since 1.0.0
     */
    public ResourcePack withDialogWarning(DialogWarning policy) throws IOException {
        if (Objects.requireNonNull(policy) == DialogWarning.SHOW) return this;
        var png = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(20, 20, BufferedImage.TYPE_INT_ARGB), "png", png);
        return builder().merge(this)
            .add("assets/minecraft/textures/gui/sprites/dialog/warning_button.png", png.toByteArray())
            .build();
    }

    /**
     * Returns a new snapshot with an optional core GUI shader overlay. While applied, this
     * also suppresses other opaque white primitives drawn with the same shader.
     * Asset-only consumers must register the overlay in their own metadata.
     *
     * @param target exact client release
     * @return an independent pack snapshot with the focus border overlay enabled
     * @throws IllegalArgumentException for unsupported targets, duplicate entries or pack limits
     */
    public ResourcePack withHiddenFocusBorder(Target target) {
        if (focusOverlay() != null) throw new IllegalArgumentException("Focus border overlay already present");
        var entries = new ArrayList<>(files.values());
        entries.add(FocusBorder.shader(target));
        return new ResourcePack(entries);
    }

    /**
     * Creates a bounded pack snapshot from the given entries.
     *
     * @param entries assets to snapshot
     * @throws IllegalArgumentException if paths repeat or pack limits are exceeded
     * @since 1.0.0
     */
    public ResourcePack(Collection<PackEntry> entries) {
        var result = new TreeMap<String, PackEntry>();
        long total = 0;
        for (var entry : entries) {
            if (result.putIfAbsent(entry.path(), entry) != null) throw new IllegalArgumentException("Duplicate asset: " + entry.path());
            total += entry.expectedSize();
            if (total > 32L * 1024 * 1024 || result.size() > 4096) throw new IllegalArgumentException("Pack limit exceeded");
        }
        files = Collections.unmodifiableNavigableMap(result);
    }

    /**
     * Returns the immutable entries in pack-relative path order.
     *
     * @return an immutable snapshot of entries sorted by path
     * @since 1.0.0
     */
    public @Unmodifiable List<PackEntry> entries() {
        return List.copyOf(files.values());
    }

    /**
     * Returns asset-only content with fresh byte arrays.
     *
     * @return an immutable asset map with fresh byte arrays
     * @since 1.0.0
     */
    public @Unmodifiable Map<String, byte[]> toMap() {
        return merged(Map.of(), Collision.FAIL);
    }

    /**
     * Sends entries to the owning host. The host controls external path collisions.
     *
     * @param sink consumer that receives the pack entries
     * @since 1.0.0
     */
    public void writeTo(PackSink sink) {
        files.values().forEach(sink::accept);
    }

    /**
     * Sends the pack entries to an external host sink.
     *
     * @param sink recipient responsible for resolving collisions
     * @since 1.0.0
     */
    public void export(PackSink sink) {
        writeTo(sink);
    }

    /**
     * Copies entries into an asset-only map, applying the collision policy to matching paths.
     *
     * @param existing host entries retained by copying their bytes
     * @param policy   behavior when a path is present in both inputs
     * @return an immutable map with detached byte arrays
     * @throws IllegalArgumentException if a path collides under the fail policy
     * @since 1.0.0
     */
    public @Unmodifiable Map<String, byte[]> merged(Map<String, byte[]> existing, Collision policy) {
        Objects.requireNonNull(policy);
        String selected = focusOverlay();
        if (selected != null) {
            for (var path : existing.keySet()) {
                if (FocusBorder.conflicts(path, selected)) {
                    throw new IllegalArgumentException("Conflicting GUI shader: " + path);
                }
            }
        }
        var result = new TreeMap<String, byte[]>();
        existing.forEach((k, v) -> result.put(k, v.clone()));
        for (var e : files.values()) {
            if (result.containsKey(e.path())) {
                if (policy == Collision.FAIL) throw new IllegalArgumentException("Asset collision: " + e.path());
                if (policy == Collision.IDENTICAL && !Arrays.equals(result.get(e.path()), e.bytes())) {
                    throw new IllegalArgumentException("Asset content differs: " + e.path());
                }
                if (policy != Collision.REPLACE) {
                    continue;
                }
            }
            result.put(e.path(), e.bytes());
        }
        return Collections.unmodifiableMap(result);
    }

    /**
     * Creates a fresh directory beneath an existing trusted parent.
     *
     * @param destination fresh destination under a trusted existing parent
     * @throws IOException if the directory already exists or an asset cannot be written
     * @since 1.0.0
     */
    public void directory(Path destination) throws IOException {
        Files.createDirectory(destination);
        for (var entry : files.values()) {
            var target = destination.resolve(entry.path());
            Files.createDirectories(target.getParent());
            Files.write(target, entry.bytes(), StandardOpenOption.CREATE_NEW);
        }
    }

    /**
     * Builds a deterministic standalone ZIP including metadata for the target client.
     *
     * @param target client pack format
     * @return fresh ZIP bytes
     * @throws IOException if ZIP generation fails
     * @since 1.0.0
     */
    public byte[] zip(Target target) throws IOException {
        return zip(target, "Viewel");
    }

    /**
     * Creates a standalone pack with a literal description.
     *
     * @param target      client pack format
     * @param description non-null plain text for the client pack list
     * @return fresh ZIP bytes
     * @throws IOException if ZIP generation fails
     * @since 1.0.0
     */
    public byte[] zip(Target target, String description) throws IOException {
        var out = new ByteArrayOutputStream();
        String version = "[" + target.major + "," + target.minor + "]";
        String format = target.major < 69 ? "\"pack_format\":" + target.major
            : "\"min_format\":" + version + ",\"max_format\":" + version;
        var escaped = new StringBuilder();
        for (char c : description.toCharArray()) {
            if (c == '"' || c == '\\') {
                escaped.append('\\').append(c);
            } else if (c < 32 || Character.isSurrogate(c)) {
                escaped.append(String.format(Locale.ROOT, "\\u%04x", (int) c));
            } else {
                escaped.append(c);
            }
        }
        String overlay = "";
        String selected = focusOverlay();
        if (selected != null) {
            if (!selected.equals(FocusBorder.path(target))) throw new IllegalArgumentException("Incompatible focus border overlay: " + selected);
            String bounds = target.major < 69 ? "\"formats\":" + target.major : format;
            overlay = ",\"overlays\":{\"entries\":[{\"directory\":\"" + FocusBorder.directory(target) + "\"," + bounds + "}]}";
        }
        String meta = "{\"pack\":{\"description\":\"" + escaped + "\"," + format + "}" + overlay + "}";
        try (var zip = new ZipOutputStream(out)) {
            write(zip, "pack.mcmeta", meta.getBytes(StandardCharsets.UTF_8));
            for (var e : files.values()) {
                write(zip, e.path(), e.bytes());
            }
        }
        return out.toByteArray();
    }

    private static void write(ZipOutputStream out, String path, byte[] data) throws IOException {
        var entry = new ZipEntry(path);
        entry.setTimeLocal(LocalDateTime.of(2000, 1, 1, 0, 0));
        out.putNextEntry(entry);
        out.write(data);
        out.closeEntry();
    }

    private @Nullable String focusOverlay() {
        String selected = null;
        for (var path : files.navigableKeySet()) {
            if (!FocusBorder.isOverlay(path)) continue;
            if (selected != null) throw new IllegalArgumentException("Multiple focus border overlays in a single-target pack");
            selected = path;
        }
        return selected;
    }

    /**
     * Computes a hexadecimal SHA-1 for resource pack delivery.
     *
     * @param zip bytes to hash
     * @return lowercase hexadecimal digest
     * @since 1.0.0
     */
    public static String sha1(byte[] zip) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(zip));
        } catch (NoSuchAlgorithmException impossible) {
            throw new AssertionError(impossible);
        }
    }

    /**
     * Starts an asset-only pack.
     *
     * @return a new single-threaded builder
     * @since 1.0.0
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Collects immutable entries. Each build takes an independent snapshot.
     *
     * @since 1.0.0
     */
    public static final class Builder {
        private final List<PackEntry> entries = new ArrayList<>();

        private Builder() {}

        /**
         * Adds an asset, copying the supplied bytes.
         *
         * @param path normalized asset path
         * @param bytes asset data
         * @return this builder
         * @throws IllegalArgumentException for an invalid path or oversized asset
         * @since 1.0.0
         */
        public Builder add(String path, byte[] bytes) {
            entries.add(new PackEntry(path, bytes));
            return this;
        }

        /**
         * Includes all entries from a pack. Duplicate paths fail at build time.
         *
         * @param pack immutable asset snapshot
         * @return this builder
         * @since 1.0.0
         */
        public Builder merge(ResourcePack pack) {
            entries.addAll(pack.files.values());
            return this;
        }

        /**
         * Validates the combined assets.
         *
         * @return an immutable, path-sorted pack
         * @throws IllegalArgumentException on duplicate paths, incompatible overlays or pack limit violations
         * @since 1.0.0
         */
        public ResourcePack build() {
            var result = new ResourcePack(entries);
            result.focusOverlay();
            return result;
        }
    }
}
