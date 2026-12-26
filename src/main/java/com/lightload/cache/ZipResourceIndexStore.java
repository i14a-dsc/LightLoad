package com.lightload.cache;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

public final class ZipResourceIndexStore {
    private static final Map<String, Map<String, List<String>>> MEMORY_CACHE = new ConcurrentHashMap<>();
    private static final ExecutorService PERSIST_EXECUTOR = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "lightload-zip-index-persist");
        thread.setDaemon(true);
        return thread;
    });

    private ZipResourceIndexStore() {
    }

    public static String fingerprint(File file, String prefix) {
        try {
            String key = file.getAbsolutePath() + "|" + file.lastModified() + "|" + file.length() + "|" + prefix;
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(key.getBytes());
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            return file.getName() + "_" + file.lastModified();
        }
    }

    public static List<String> find(Path cacheDirectory, String archive, String typeName) {
        Map<String, List<String>> archiveCache = MEMORY_CACHE.get(archive);
        if (archiveCache != null) {
            List<String> cached = archiveCache.get(typeName);
            if (cached != null) return cached;
        }

        try {
            Path indexFile = cacheDirectory.resolve("zip-index").resolve(archive).resolve(typeName + ".txt");
            if (Files.exists(indexFile)) {
                List<String> lines = Files.readAllLines(indexFile);
                MEMORY_CACHE.computeIfAbsent(archive, k -> new ConcurrentHashMap<>()).put(typeName, lines);
                return lines;
            }
        } catch (IOException ignored) {
        }
        return null;
    }

    public static void record(Path cacheDirectory, String archive, String typeName, List<String> entries) {
        MEMORY_CACHE.computeIfAbsent(archive, k -> new ConcurrentHashMap<>()).put(typeName, entries);
    }

    public static void persistAsync(Path cacheDirectory) {
        if (MEMORY_CACHE.isEmpty()) return;
        Map<String, Map<String, List<String>>> snapshot = new ConcurrentHashMap<>(MEMORY_CACHE);
        PERSIST_EXECUTOR.submit(() -> persist(cacheDirectory, snapshot));
    }

    private static void persist(Path cacheDirectory, Map<String, Map<String, List<String>>> data) {
        try {
            Path indexRoot = cacheDirectory.resolve("zip-index");
            Files.createDirectories(indexRoot);

            for (Map.Entry<String, Map<String, List<String>>> archiveEntry : data.entrySet()) {
                String archive = archiveEntry.getKey();
                Path archiveDir = indexRoot.resolve(archive);
                Files.createDirectories(archiveDir);

                for (Map.Entry<String, List<String>> typeEntry : archiveEntry.getValue().entrySet()) {
                    String typeName = typeEntry.getKey();
                    List<String> entries = typeEntry.getValue();
                    Path indexFile = archiveDir.resolve(typeName + ".txt");
                    String content = entries.stream().collect(Collectors.joining("\n"));
                    Files.writeString(indexFile, content, StandardOpenOption.CREATE,
                            StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
                }
            }
        } catch (IOException ignored) {
        }
    }
}
