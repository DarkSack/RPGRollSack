package com.sack.rpgroll.dungeons.natural.site;

import com.sack.rpgroll.dungeons.util.AtomicFiles;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.logging.Logger;

/**
 * Las ruinas de cada mundo en {@code data/naturals/<uuid>.yml}, cargadas la primera vez que se piden. Se usa solo
 * desde el hilo principal; la escritura a disco va en {@code async}.
 */
public final class SiteStore {

    private final Path folder;
    private final Executor async;
    private final Logger logger;
    private final Map<UUID, Map<SiteKey, SiteRecord>> worlds = new HashMap<>();
    private final Set<UUID> dirty = new LinkedHashSet<>();

    public SiteStore(Path folder /* data/naturals */, Executor async, Logger logger) {
        this.folder = folder;
        this.async = async;
        this.logger = logger;
    }

    public Optional<SiteRecord> get(SiteKey key) {
        return Optional.ofNullable(world(key.world()).get(key));
    }

    public SiteRecord getOrCreate(SiteKey key, String naturalId) {
        return world(key.world()).computeIfAbsent(key, k -> new SiteRecord(naturalId));
    }

    /** Ese mundo se guardará en el próximo {@link #saveDirty}. */
    public void markDirty(SiteKey key) {
        dirty.add(key.world());
    }

    /** Guarda los mundos cambiados fuera del hilo principal. Se llama una vez por segundo. */
    public void saveDirty() {
        for (UUID world : List.copyOf(dirty)) {
            byte[] snapshot = snapshot(world);
            Path file = file(world);
            async.execute(() -> write(file, snapshot));
        }
        dirty.clear();
    }

    /** Síncrono, en {@code onDisable}. */
    public void flush() {
        for (UUID world : List.copyOf(dirty)) {
            write(file(world), snapshot(world));
        }
        dirty.clear();
    }

    public int clearedCount(String naturalId) {
        int count = 0;
        for (Map<SiteKey, SiteRecord> sites : worlds.values()) {
            for (SiteRecord record : sites.values()) {
                if (record.cleared() && record.naturalId().equals(naturalId)) {
                    count++;
                }
            }
        }
        return count;
    }

    private Map<SiteKey, SiteRecord> world(UUID world) {
        return worlds.computeIfAbsent(world, this::load);
    }

    private Path file(UUID world) {
        return folder.resolve(world + ".yml");
    }

    private Map<SiteKey, SiteRecord> load(UUID world) {
        Map<SiteKey, SiteRecord> sites = new LinkedHashMap<>();
        Path file = file(world);
        if (!Files.isRegularFile(file)) {
            return sites;
        }
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.loadFromString(Files.readString(file, StandardCharsets.UTF_8));
        } catch (IOException | InvalidConfigurationException e) {
            setAside(file, e);
            return sites;
        }
        for (Map<?, ?> raw : yaml.getMapList("sites")) {
            Optional<SiteKey> key = SiteKey.parse(String.valueOf(raw.get("key")));
            Object natural = raw.get("natural");
            if (key.isEmpty() || natural == null) {
                logger.warning("Ruina natural ilegible en " + file.getFileName() + ", se ignora: " + raw);
                continue;
            }
            SiteRecord record = new SiteRecord(natural.toString());
            record.restore(Boolean.TRUE.equals(raw.get("cleared")), number(raw.get("cleared-at")));
            longs(raw.get("containers"), record.containers());
            longs(raw.get("scanned-chunks"), record.scannedChunks());
            sites.put(key.get(), record);
        }
        return sites;
    }

    private void setAside(Path file, Exception cause) {
        Path aside = file.resolveSibling(file.getFileName() + ".roto");
        logger.warning("✘ " + file.getFileName() + " no se puede leer (" + cause.getMessage()
                + "): se aparta como " + aside.getFileName() + " y las ruinas de ese mundo empiezan de cero.");
        try {
            Files.move(file, aside, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            logger.warning("✘ No se pudo apartar " + file.getFileName() + ": " + e.getMessage());
        }
    }

    private byte[] snapshot(UUID world) {
        List<Map<String, Object>> list = new ArrayList<>();
        world(world).forEach((key, record) -> {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("key", key.asString());
            entry.put("natural", record.naturalId());
            entry.put("cleared", record.cleared());
            entry.put("cleared-at", record.clearedAt());
            entry.put("containers", List.copyOf(record.containers()));
            entry.put("scanned-chunks", List.copyOf(record.scannedChunks()));
            list.add(entry);
        });
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("sites", list);
        return yaml.saveToString().getBytes(StandardCharsets.UTF_8);
    }

    private void write(Path file, byte[] content) {
        try {
            AtomicFiles.write(file, content);
        } catch (IOException e) {
            logger.warning("✘ No se pudo guardar " + file.getFileName() + ": " + e.getMessage());
        }
    }

    private static long number(Object value) {
        return value instanceof Number n ? n.longValue() : 0;
    }

    private static void longs(Object value, Set<Long> into) {
        if (value instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof Number n) {
                    into.add(n.longValue());
                }
            }
        }
    }
}
