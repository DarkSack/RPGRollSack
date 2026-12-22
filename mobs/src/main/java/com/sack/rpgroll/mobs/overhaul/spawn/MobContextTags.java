package com.sack.rpgroll.mobs.overhaul.spawn;

import com.sack.rpgroll.mobs.region.MobRegion;
import com.sack.rpgroll.mobs.region.MobRegionManager;

import org.bukkit.Location;
import org.bukkit.World;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Etiquetas de contexto de un sitio: las {@code tags:} de las regiones de
 * Mobs que lo contienen más los eventos activos del mundo
 * ({@code event:<id>}). Otros plugins (Disasters, WorldForge, Seasons)
 * pueden activar eventos con {@link #start}/{@link #stop} sin depender de Mobs
 * más que por esta API.
 */
public final class MobContextTags {

    private final MobRegionManager regions;
    private final Map<String, Set<String>> events = new HashMap<>();

    public MobContextTags(MobRegionManager regions) {
        this.regions = regions;
    }

    public Set<String> tags(World world, Location location) {

        Set<String> result = new HashSet<>();

        for (MobRegion region : regions.getAll()) {
            if (!region.tags().isEmpty() && region.contains(location)) {
                region.tags().forEach(tag -> result.add(tag.toLowerCase(Locale.ROOT)));
            }
        }

        for (String event : events.getOrDefault(world.getName(), Set.of())) {
            result.add("event:" + event);
        }

        return result;
    }

    /** Ids de todas las regiones de Mobs. */
    public Set<String> allRegionIds() {
        Set<String> ids = new HashSet<>();
        regions.getAll().forEach(region -> ids.add(region.id()));
        return ids;
    }

    /** Ids de las regiones de Mobs que contienen el sitio. */
    public Set<String> regionIds(Location location) {

        Set<String> result = new HashSet<>();
        for (MobRegion region : regions.getAll()) {
            if (region.contains(location)) {
                result.add(region.id());
            }
        }
        return result;
    }

    public void start(String world, String eventId) {
        events.computeIfAbsent(world, key -> new HashSet<>()).add(eventId.toLowerCase(Locale.ROOT));
    }

    public void stop(String world, String eventId) {
        Set<String> active = events.get(world);
        if (active != null) {
            active.remove(eventId.toLowerCase(Locale.ROOT));
        }
    }

    public Set<String> activeEvents(String world) {
        return Set.copyOf(events.getOrDefault(world, Set.of()));
    }

}
