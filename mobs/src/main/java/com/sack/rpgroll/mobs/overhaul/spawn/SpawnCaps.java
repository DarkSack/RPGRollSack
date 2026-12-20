package com.sack.rpgroll.mobs.overhaul.spawn;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Contadores en memoria de variantes vivas (sin {@code getEntities()} por
 * aparición). Los mantienen {@code EntityAddToWorldEvent} y
 * {@code EntityRemoveFromWorldEvent}. Los animales se cuentan aparte. Un solo hilo (el principal).
 */
public final class SpawnCaps {

    private record Slot(boolean fauna, String chunk, String world, String family, UUID nearestPlayer) {
    }

    private volatile PerformanceSettings settings;

    private final Map<UUID, Slot> slots = new HashMap<>();
    private final Map<String, Integer> perChunk = new HashMap<>();
    private final Map<String, Integer> perPlayer = new HashMap<>();
    private final Map<String, Integer> perFamily = new HashMap<>();
    private final Map<String, Integer> perWorld = new HashMap<>();

    private long rejected;

    public SpawnCaps(PerformanceSettings settings) {
        this.settings = settings;
    }

    public void settings(PerformanceSettings settings) {
        this.settings = settings;
    }

    public PerformanceSettings settings() {
        return settings;
    }

    public boolean allows(long chunkKey, String world, String family, UUID nearestPlayer) {
        return allows(false, chunkKey, world, family, nearestPlayer);
    }

    public boolean allows(boolean fauna, long chunkKey, String world, String family, UUID nearestPlayer) {

        PerformanceSettings.Limits limits = settings.limits(fauna);
        boolean ok = perChunk.getOrDefault(chunk(fauna, world, chunkKey), 0) < limits.perChunk()
                && perFamily.getOrDefault(family(world, family), 0) < limits.perFamilyPerWorld()
                && perWorld.getOrDefault(group(fauna, world), 0) < limits.perWorld()
                && (nearestPlayer == null
                        || perPlayer.getOrDefault(group(fauna, nearestPlayer), 0) < limits.perPlayer());

        if (!ok) {
            rejected++;
        }
        return ok;
    }

    public void add(UUID entity, long chunkKey, String world, String family, UUID nearestPlayer) {
        add(entity, false, chunkKey, world, family, nearestPlayer);
    }

    public void add(UUID entity, boolean fauna, long chunkKey, String world, String family, UUID nearestPlayer) {

        remove(entity);

        Slot slot = new Slot(fauna, chunk(fauna, world, chunkKey), world, family, nearestPlayer);
        slots.put(entity, slot);
        perChunk.merge(slot.chunk(), 1, Integer::sum);
        perFamily.merge(family(world, family), 1, Integer::sum);
        perWorld.merge(group(fauna, world), 1, Integer::sum);
        if (nearestPlayer != null) {
            perPlayer.merge(group(fauna, nearestPlayer), 1, Integer::sum);
        }
    }

    public void remove(UUID entity) {

        Slot slot = slots.remove(entity);
        if (slot == null) {
            return;
        }

        decrement(perChunk, slot.chunk());
        decrement(perFamily, family(slot.world(), slot.family()));
        decrement(perWorld, group(slot.fauna(), slot.world()));
        if (slot.nearestPlayer() != null) {
            decrement(perPlayer, group(slot.fauna(), slot.nearestPlayer()));
        }
    }

    public void moveChunk(UUID entity, long newChunkKey) {

        Slot slot = slots.get(entity);
        if (slot == null) {
            return;
        }

        String target = chunk(slot.fauna(), slot.world(), newChunkKey);
        if (target.equals(slot.chunk())) {
            return;
        }

        decrement(perChunk, slot.chunk());
        perChunk.merge(target, 1, Integer::sum);
        slots.put(entity, new Slot(slot.fauna(), target, slot.world(), slot.family(), slot.nearestPlayer()));
    }

    public int count(String world, String family) {
        return perFamily.getOrDefault(family(world, family), 0);
    }

    public Map<String, Integer> countsByFamily() {
        return Map.copyOf(perFamily);
    }

    public int tracked() {
        return slots.size();
    }

    public long rejected() {
        return rejected;
    }

    private static String group(boolean fauna, Object key) {
        return (fauna ? "fauna|" : "") + key;
    }

    private static String chunk(boolean fauna, String world, long chunkKey) {
        return group(fauna, world + "|" + chunkKey);
    }

    private static String family(String world, String family) {
        return world + "|" + family;
    }

    private static <K> void decrement(Map<K, Integer> map, K key) {
        map.computeIfPresent(key, (k, v) -> v <= 1 ? null : v - 1);
    }

}
