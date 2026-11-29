package com.sack.rpgroll.traps.location;

import com.sack.rpgroll.common.yaml.YamlSaver;
import com.sack.rpgroll.traps.core.TrapState;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.IOException;
import java.util.Collection;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.ToDoubleFunction;
import java.util.Optional;
import java.util.UUID;

/**
 * Persiste todas las ubicaciones físicas de trampas en un único archivo
 * (locations.yml), incluyendo su estado de instancia — a diferencia de
 * PlacedCrateManager (solo posición), acá el estado importa: al reiniciar
 * el server una trampa DEPLETED o en COOLDOWN debe seguir así, no volver a
 * ARMED de gratis.
 */
public class PlacedTrapManager {

    private final Plugin plugin;
    private final File file;
    private final Map<String, PlacedTrap> placements = new ConcurrentHashMap<>();
    /** owner de locations.yml que no es un UUID: se conserva para reescribirlo sin cambios. */
    private final Map<String, String> unreadableOwners = new ConcurrentHashMap<>();
    /** Índice "mundo|chunkX|chunkZ" → ids de las trampas cuyo bloque/zona (más su radio) toca ese chunk. */
    private final Map<String, Set<String>> chunkIndex = new ConcurrentHashMap<>();
    private volatile ToDoubleFunction<String> radiusLookup = id -> 0;
    private final AtomicBoolean dirty = new AtomicBoolean();
    private final Object writeLock = new Object();

    public PlacedTrapManager(Plugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "locations.yml");
    }

    public void load() {

        // Quien escucha (los modelos de detalle) se entera de lo que se descarta y de lo que entra.
        PlacedTrapListener current = listener;
        if (current != null) {
            placements.values().forEach(current::onRemoved);
        }

        placements.clear();
        chunkIndex.clear();
        unreadableOwners.clear();

        if (!file.exists()) {
            return;
        }

        YamlConfiguration config = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection section = config.getConfigurationSection("locations");

        if (section == null) {
            return;
        }

        int depleted = 0;

        for (String placementId : section.getKeys(false)) {

            ConfigurationSection entry = section.getConfigurationSection(placementId);
            if (entry == null) {
                continue;
            }

            // Antes las minas gastadas se guardaban como DEPLETED para siempre; ahora se borran al gastarse.
            if ("DEPLETED".equals(entry.getString("state"))) {
                depleted++;
                continue;
            }

            try {

                Integer x2 = entry.contains("x2") ? entry.getInt("x2") : null;
                Integer y2 = entry.contains("y2") ? entry.getInt("y2") : null;
                Integer z2 = entry.contains("z2") ? entry.getInt("z2") : null;

                TrapState state;
                try {
                    state = TrapState.valueOf(entry.getString("state", "ARMED"));
                } catch (IllegalArgumentException e) {
                    state = TrapState.ARMED;
                }

                UUID owner = null;
                String rawOwner = entry.getString("owner");
                if (rawOwner != null) {
                    try {
                        owner = UUID.fromString(rawOwner);
                    } catch (IllegalArgumentException e) {
                        // No se pierde el dato: se reescribe tal cual al guardar y la trampa no pasa a ser de admin sin avisar.
                        unreadableOwners.put(placementId, rawOwner);
                        plugin.getLogger().warning("✘ Trampa '" + placementId + "': owner ilegible '" + rawOwner
                                + "'; se conserva sin dueño y el valor original se mantiene en locations.yml.");
                    }
                }

                Material camouflage = null;
                String rawCamouflage = entry.getString("camouflage");
                if (rawCamouflage != null) {
                    camouflage = Material.matchMaterial(rawCamouflage);
                    if (camouflage == null) {
                        plugin.getLogger().warning("✘ Trampa '" + placementId + "': camuflaje ilegible '"
                                + rawCamouflage + "'; se carga sin camuflaje.");
                    }
                }

                long expiresAt = entry.getLong("cooldown-expires-at", 0);
                // Caída tras el disparo: se carga como cooldown vencido; el primer tick la rearma y restaura el camuflaje.
                if (state == TrapState.TRIGGERED) {
                    state = TrapState.COOLDOWN;
                    expiresAt = 0;
                }

                PlacedTrap placed = new PlacedTrap(
                        placementId,
                        entry.getString("trap-id"),
                        entry.getString("world"),
                        entry.getInt("x"),
                        entry.getInt("y"),
                        entry.getInt("z"),
                        x2, y2, z2,
                        state,
                        entry.getInt("charges-remaining", -1),
                        expiresAt,
                        owner, camouflage);

                placements.put(placementId, placed);
                index(placed);
                if (current != null) {
                    current.onAdded(placed);
                }

            } catch (Exception e) {
                plugin.getLogger().warning(
                        "✘ Ubicación de trampa inválida '" + placementId + "': " + e.getMessage());
            }
        }

        if (depleted > 0) {
            save();
            plugin.getLogger().info("✔ " + depleted + " trampa(s) ya gastada(s) quitadas de locations.yml.");
        }

        plugin.getLogger().info("✔ " + placements.size() + " ubicación(es) de trampa cargadas.");
    }

    /** Guardado inmediato (altas y bajas: una trampa puesta o recogida debe llegar a disco ya). */
    public void save() {
        saveNow();
    }

    public void saveNow() {
        dirty.set(false);
        write();
    }

    /** Marca cambios de estado (cargas, cooldown) para escribirlos en lote. */
    public void markDirty() {
        dirty.set(true);
    }

    /** Escribe una sola vez si había cambios pendientes; seguro de llamar desde un hilo asíncrono. */
    public boolean flushIfDirty() {
        if (!dirty.compareAndSet(true, false)) {
            return false;
        }
        write();
        return true;
    }

    /** Radio de efecto por tipo de trampa, para que el índice por chunk cubra a las de área. */
    public void setRadiusLookup(ToDoubleFunction<String> radiusByTrapId) {
        this.radiusLookup = radiusByTrapId;
        reindex();
    }

    /** Reconstruye todo el índice con los radios actuales (tras recargar los tipos de trampa). */
    public void reindex() {
        chunkIndex.clear();
        placements.values().forEach(this::index);
    }

    public List<PlacedTrap> inChunk(String world, int chunkX, int chunkZ) {
        Set<String> ids = chunkIndex.get(chunkKey(world, chunkX, chunkZ));
        if (ids == null) {
            return List.of();
        }
        List<PlacedTrap> result = new ArrayList<>(ids.size());
        for (String id : ids) {
            PlacedTrap p = placements.get(id);
            if (p != null) {
                result.add(p);
            }
        }
        return result;
    }

    public int countOwnedBy(UUID owner) {
        return (int) placements.values().stream().filter(p -> owner.equals(p.owner())).count();
    }

    private static String chunkKey(String world, int cx, int cz) {
        return world + "|" + cx + "|" + cz;
    }

    private void forEachChunkKey(PlacedTrap p, java.util.function.Consumer<String> action) {
        int r = (int) Math.ceil(Math.max(0, radiusLookup.applyAsDouble(p.trapId())));
        int x2 = p.isZone() ? p.x2() : p.x();
        int z2 = p.isZone() ? p.z2() : p.z();
        int minCx = (Math.min(p.x(), x2) - r) >> 4;
        int maxCx = (Math.max(p.x(), x2) + r) >> 4;
        int minCz = (Math.min(p.z(), z2) - r) >> 4;
        int maxCz = (Math.max(p.z(), z2) + r) >> 4;
        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
                action.accept(chunkKey(p.world(), cx, cz));
            }
        }
    }

    private void index(PlacedTrap p) {
        forEachChunkKey(p, key -> chunkIndex.computeIfAbsent(key, k -> ConcurrentHashMap.newKeySet()).add(p.placementId()));
    }

    private void unindex(PlacedTrap p) {
        forEachChunkKey(p, key -> chunkIndex.computeIfPresent(key, (k, set) -> {
            set.remove(p.placementId());
            return set.isEmpty() ? null : set;
        }));
    }

    private void write() {
        synchronized (writeLock) {
            writeLocked();
        }
    }

    private void writeLocked() {

        YamlConfiguration config = new YamlConfiguration();

        for (PlacedTrap placed : placements.values()) {

            String path = "locations." + placed.placementId();

            config.set(path + ".trap-id", placed.trapId());
            config.set(path + ".world", placed.world());
            config.set(path + ".x", placed.x());
            config.set(path + ".y", placed.y());
            config.set(path + ".z", placed.z());

            if (placed.isZone()) {
                config.set(path + ".x2", placed.x2());
                config.set(path + ".y2", placed.y2());
                config.set(path + ".z2", placed.z2());
            }

            config.set(path + ".state", placed.state().name());
            config.set(path + ".charges-remaining", placed.chargesRemaining());
            config.set(path + ".cooldown-expires-at", placed.cooldownExpiresAtMillis());

            if (placed.owner() != null) {
                config.set(path + ".owner", placed.owner().toString());
            } else if (unreadableOwners.containsKey(placed.placementId())) {
                config.set(path + ".owner", unreadableOwners.get(placed.placementId()));
            }
            if (placed.camouflage() != null) {
                config.set(path + ".camouflage", placed.camouflage().name());
            }
        }

        try {

            File parent = file.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }

            YamlSaver.save(config, file);

        } catch (IOException e) {
            plugin.getLogger().severe("✘ Error guardando locations.yml: " + e.getMessage());
        }
    }

    private volatile PlacedTrapListener listener;

    public void setListener(PlacedTrapListener listener) {
        this.listener = listener;
    }

    public PlacedTrap addPoint(String trapId, Location location, int initialCharges) {

        String placementId = UUID.randomUUID().toString().substring(0, 8);

        PlacedTrap placed = new PlacedTrap(
                placementId, trapId, location.getWorld().getName(),
                location.getBlockX(), location.getBlockY(), location.getBlockZ(),
                null, null, null,
                TrapState.ARMED, initialCharges, 0);

        placements.put(placementId, placed);
        index(placed);
        saveNow();
        if (listener != null) {
            listener.onAdded(placed);
        }

        return placed;
    }

    public PlacedTrap addZone(String trapId, Location cornerA, Location cornerB, int initialCharges) {

        String placementId = UUID.randomUUID().toString().substring(0, 8);

        PlacedTrap placed = new PlacedTrap(
                placementId, trapId, cornerA.getWorld().getName(),
                cornerA.getBlockX(), cornerA.getBlockY(), cornerA.getBlockZ(),
                cornerB.getBlockX(), cornerB.getBlockY(), cornerB.getBlockZ(),
                TrapState.ARMED, initialCharges, 0);

        placements.put(placementId, placed);
        index(placed);
        saveNow();
        if (listener != null) {
            listener.onAdded(placed);
        }

        return placed;
    }

    public boolean remove(String placementId) {

        unreadableOwners.remove(placementId);
        PlacedTrap old = placements.remove(placementId);
        boolean removed = old != null;

        if (removed) {
            unindex(old);
            saveNow();
            if (listener != null) {
                listener.onRemoved(old);
            }
        }

        return removed;
    }

    public Optional<PlacedTrap> get(String placementId) {
        return Optional.ofNullable(placements.get(placementId));
    }

    /** Actualiza una instancia existente; el guardado va diferido (flushIfDirty). */
    public void update(PlacedTrap placed) {
        PlacedTrap old = placements.replace(placed.placementId(), placed);
        if (old == null) {
            return; // ya la quitaron (p. ej. otra acción en el mismo tick): no se resucita
        }
        unindex(old);
        index(placed);
        // Dueño y camuflaje cambian al colocar: a disco ya; cargas y cooldown van en lote.
        if (Objects.equals(old.owner(), placed.owner()) && old.camouflage() == placed.camouflage()) {
            markDirty();
        } else {
            saveNow();
        }
        if (listener != null && old.state() != placed.state()) {
            listener.onStateChanged(old, placed);
        }
    }

    public Optional<PlacedTrap> findAt(Location location) {
        return PlacedTrap.tryFind(placements.values(), location);
    }

    /** Todas las instancias cuyo punto/zona contiene esta location — dos trampas pueden solaparse a propósito (ej. una protege el bloque, otra dispara al pisarlo). */
    public java.util.List<PlacedTrap> findAllAt(Location location) {
        return placements.values().stream().filter(p -> p.contains(location)).toList();
    }

    public Collection<PlacedTrap> getAll() {
        return placements.values();
    }

}
