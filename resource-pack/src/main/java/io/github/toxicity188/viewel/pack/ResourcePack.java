package io.github.toxicity188.viewel.pack;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.time.LocalDateTime;
import java.util.*;
import java.util.zip.*;

/** Bounded asset snapshot. Standalone archives include target metadata; merge exports only emit assets. */
public final class ResourcePack {
    public enum Collision { FAIL, KEEP, REPLACE }
    public enum Target {
        MC_26_3(97,1), MC_26_4(104,0);
        final int major,minor;
        Target(int major,int minor) { this.major=major; this.minor=minor; }
    }
    private final NavigableMap<String,PackEntry> files;
    public ResourcePack(Collection<PackEntry> entries) {
        var result = new TreeMap<String,PackEntry>();
        long total = 0;
        for (var entry : entries) {
            if (result.putIfAbsent(entry.path(),entry)!=null) throw new IllegalArgumentException("Duplicate asset: "+entry.path());
            total += entry.expectedSize();
            if (total>32L*1024*1024 || result.size()>4096) throw new IllegalArgumentException("Pack limit exceeded");
        }
        files = Collections.unmodifiableNavigableMap(result);
    }
    /** Returns the immutable entries in pack-relative path order. */
    public List<PackEntry> entries() { return List.copyOf(files.values()); }
    /** Returns asset-only content with fresh byte arrays. */
    public Map<String,byte[]> toMap() { return merged(Map.of(),Collision.FAIL); }
    /** Sends entries to the owning host. The host controls external path collisions. */
    public void writeTo(PackSink sink) { files.values().forEach(sink::accept); }
    public void export(PackSink sink) { writeTo(sink); }
    public Map<String,byte[]> merged(Map<String,byte[]> existing, Collision policy) {
        Objects.requireNonNull(policy);
        var result = new TreeMap<String,byte[]>();
        existing.forEach((k,v)->result.put(k,v.clone()));
        for (var e : files.values()) {
            if (result.containsKey(e.path())) {
                if (policy==Collision.FAIL) throw new IllegalArgumentException("Asset collision: "+e.path());
                if (policy==Collision.KEEP) continue;
            }
            result.put(e.path(),e.bytes());
        }
        return Collections.unmodifiableMap(result);
    }
    /** Creates a fresh directory beneath an existing trusted parent. */
    public void directory(Path destination) throws IOException {
        Files.createDirectory(destination);
        for (var entry : files.values()) {
            var target=destination.resolve(entry.path());
            Files.createDirectories(target.getParent());
            Files.write(target,entry.bytes(),StandardOpenOption.CREATE_NEW);
        }
    }
    public byte[] zip(Target target) throws IOException {
        var out = new ByteArrayOutputStream();
        String version="["+target.major+","+target.minor+"]";
        String meta="{\"pack\":{\"description\":\"Viewel RPG journal\",\"min_format\":"+version+",\"max_format\":"+version+"}}";
        try (var zip=new ZipOutputStream(out)) {
            write(zip,"pack.mcmeta",meta.getBytes(StandardCharsets.UTF_8));
            for(var e:files.values()) write(zip,e.path(),e.bytes());
        }
        return out.toByteArray();
    }
    private static void write(ZipOutputStream out,String path,byte[] data) throws IOException {
        var entry=new ZipEntry(path);
        entry.setTimeLocal(LocalDateTime.of(2000,1,1,0,0));
        out.putNextEntry(entry); out.write(data); out.closeEntry();
    }
    public static String sha1(byte[] zip) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(zip)); }
        catch (NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
    }
}
