package com.sack.rpgroll.mobs.overhaul.spawn;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Contadores en memoria de variantes vivas (sin {@code getEntities()} por
 * aparición). Los mantienen {@code EntityAddToWorldEvent} y
 * {@code EntityRemoveFromWorldEvent}. Un solo hilo (el principal).
 */
public final class SpawnCaps {

    private record Slot(String chunk, String world, String family, UUID nearestPlayer) {
    }

    private volatile PerformanceSettings settings;

    private final Map<UUID, Slot> slots = new HashMap<>();
    private final Map<String, Integer> perChunk = new HashMap<>();
    private final Map<UUID, Integer> perPlayer = new HashMap<>();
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

    public boolean allows(long chunkKey, String world, String family, Collection<UUID> nearbyPlayers) {

        boolean ok = perChunk.getOrDefault(chunk(world, chunkKey), 0) < settings.perChunk()
                && perFamily.getOrDefault(family(world, family), 0) < settings.perFamilyPerWorld()
                && perWorld.getOrDefault(world, 0) < settings.perWorld()
                && nearbyPlayers.stream().allMatch(p -> perPlayer.getOrDefault(p, 0) < settings.perPlayer());

        if (!ok) {
            rejected++;
        }
        return ok;
    }

    public void add(UUID entity, long chunkKey, String world, String family, UUID nearestPlayer) {

        remove(entity);

        Slot slot = new Slot(chunk(world, chunkKey), world, family, nearestPlayer);
        slots.put(entity, slot);
        perChunk.merge(slot.chunk(), 1, Integer::sum);
        perFamily.merge(family(world, family), 1, Integer::sum);
        perWorld.merge(world, 1, Integer::sum);
        if (nearestPlayer != null) {
            perPlayer.merge(nearestPlayer, 1, Integer::sum);
        }
    }

    public void remove(UUID entity) {

        Slot slot = slots.remove(entity);
        if (slot == null) {
            return;
        }

        decrement(perChunk, slot.chunk());
        decrement(perFamily, family(slot.world(), slot.family()));
        decrement(perWorld, slot.world());
        if (slot.nearestPlayer() != null) {
            decrement(perPlayer, slot.nearestPlayer());
        }
    }

    public void moveChunk(UUID entity, long newChunkKey) {

        Slot slot = slots.get(entity);
        if (slot == null) {
            return;
        }

        String target = chunk(slot.world(), newChunkKey);
        if (target.equals(slot.chunk())) {
            return;
        }

        decrement(perChunk, slot.chunk());
        perChunk.merge(target, 1, Integer::sum);
        slots.put(entity, new Slot(target, slot.world(), slot.family(), slot.nearestPlayer()));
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

    private static String chunk(String world, long chunkKey) {
        return world + "|" + chunkKey;
    }

    private static String family(String world, String family) {
        return world + "|" + family;
    }

    private static <K> void decrement(Map<K, Integer> map, K key) {
        map.computeIfPresent(key, (k, v) -> v <= 1 ? null : v - 1);
    }

}
