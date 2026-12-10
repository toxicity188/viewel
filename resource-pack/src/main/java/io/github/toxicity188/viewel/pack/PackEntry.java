package io.github.toxicity188.viewel.pack;

import java.util.Objects;
import java.util.function.Supplier;

/** Immutable owned file. A supplier returned by this entry provides fresh bytes. */
public record PackEntry(String path, byte[] bytes) {
    public PackEntry {
        if (!path.matches("assets/[a-z0-9_-]+/(font|textures)/[a-z0-9_./-]+")
                || path.contains("//") || java.util.Arrays.stream(path.split("/",-1)).anyMatch(s -> s.isEmpty() || s.equals(".") || s.equals("..")))
            throw new IllegalArgumentException("Invalid asset path: " + path);
        if (Objects.requireNonNull(bytes).length > 8_388_608) throw new IllegalArgumentException("Asset too large");
        bytes = bytes.clone();
    }
    @Override public byte[] bytes() { return bytes.clone(); }
    public int expectedSize() { return bytes.length; }
    public Supplier<byte[]> supplier() { return this::bytes; }
}
