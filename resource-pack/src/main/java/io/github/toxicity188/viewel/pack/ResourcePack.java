package io.github.toxicity188.viewel.pack;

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
        REPLACE
    }

    /**
     * Minecraft client versions with verified standalone pack metadata.
     *
     * @since 1.0.0
     */
    public enum Target {
        /**
         * Uses the standalone pack format for Minecraft 26.3.
         *
         * @since 1.0.0
         */
        MC_26_3(97, 1),
        /**
         * Uses the standalone pack format for Minecraft 26.4.
         *
         * @since 1.0.0
         */
        MC_26_4(104, 0);
        final int major;
        final int minor;

        Target(int major, int minor) {
            this.major = major;
            this.minor = minor;
        }
    }

    private final NavigableMap<String, PackEntry> files;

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
    public List<PackEntry> entries() {
        return List.copyOf(files.values());
    }

    /**
     * Returns asset-only content with fresh byte arrays.
     *
     * @return an immutable asset map with fresh byte arrays
     * @since 1.0.0
     */
    public Map<String, byte[]> toMap() {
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
    public Map<String, byte[]> merged(Map<String, byte[]> existing, Collision policy) {
        Objects.requireNonNull(policy);
        var result = new TreeMap<String, byte[]>();
        existing.forEach((k, v) -> result.put(k, v.clone()));
        for (var e : files.values()) {
            if (result.containsKey(e.path())) {
                if (policy == Collision.FAIL) throw new IllegalArgumentException("Asset collision: " + e.path());
                if (policy == Collision.KEEP) continue;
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
        var out = new ByteArrayOutputStream();
        String version = "[" + target.major + "," + target.minor + "]";
        String meta = "{\"pack\":{\"description\":\"Viewel RPG journal\",\"min_format\":" + version + ",\"max_format\":" + version + "}}";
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
}
