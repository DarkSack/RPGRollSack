package com.sack.rpgroll.mobs.overhaul.action;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Consumer;

/**
 * Terrenos de GriefPrevention y regiones de WorldGuard: ahí ninguna criatura pone ni quita bloques. El evento no basta:
 * GriefPrevention no lo cancela para zombis ni esqueletos, y WorldGuard cuenta como miembro a quien ya está dentro.
 * Por reflexión, sin depender de ellos; si no se puede preguntar, el bloque cuenta como protegido.
 */
public class ProtectedLand {

    interface Lookup {
        boolean covers(Block block) throws ReflectiveOperationException;
    }

    private final Map<String, Lookup> lookups = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    private final Consumer<String> warn;
    private final Set<String> broken = new HashSet<>();
    private Collection<String> respected;

    public ProtectedLand(Consumer<String> warn) {
        this(Map.of("GriefPrevention", new Claims(), "WorldGuard", new Regions()), warn);
    }

    ProtectedLand(Map<String, Lookup> lookups, Consumer<String> warn) {
        this.lookups.putAll(lookups);
        this.warn = warn;
        this.respected = this.lookups.keySet();
    }

    /** {@code respect-land} de {@code performance.yml}. */
    public void respect(List<String> plugins) {
        plugins.stream().filter(name -> !lookups.containsKey(name)).forEach(name -> warn.accept(
                "respect-land: no se conoce «" + name + "» (valen " + String.join(" y ", lookups.keySet()) + ")"));
        respected = plugins.stream().filter(lookups::containsKey).toList();
        broken.clear();
    }

    public boolean covers(Block block) {
        for (String name : respected) {
            try {
                if (lookups.get(name).covers(block)) {
                    return true;
                }
            } catch (ReflectiveOperationException | LinkageError | RuntimeException failure) {
                if (broken.add(name)) {
                    warn.accept("No se pudo preguntar a " + name + " (" + failure + "): las criaturas no tocarán bloques.");
                }
                return true;
            }
        }
        return false;
    }

    private static Plugin enabled(String name) {
        Plugin plugin = Bukkit.getPluginManager().getPlugin(name);
        return plugin != null && plugin.isEnabled() ? plugin : null;
    }

    /** {@code GriefPrevention.instance.dataStore.getClaimAt(Location, ignoreHeight, cached)}; null = sin terreno. */
    private static final class Claims implements Lookup {

        private Object dataStore;
        private Method getClaimAt;

        @Override
        public boolean covers(Block block) throws ReflectiveOperationException {
            Plugin plugin = enabled("GriefPrevention");
            if (plugin == null) {
                return false;
            }
            if (getClaimAt == null) {
                dataStore = plugin.getClass().getField("dataStore").get(plugin);
                Class<?> claim = Class.forName("me.ryanhamshire.GriefPrevention.Claim", true,
                        plugin.getClass().getClassLoader());
                getClaimAt = dataStore.getClass().getMethod("getClaimAt", Location.class, boolean.class, claim);
            }
            return getClaimAt.invoke(dataStore, block.getLocation(), true, null) != null;
        }
    }

    /** {@code RegionManager.getApplicableRegions(BlockVector3).size()}: no cuenta la global. */
    private static final class Regions implements Lookup {

        private Object container;
        private Method adapt;
        private Method manager;
        private Method at;
        private Method applicable;
        private Method size;

        @Override
        public boolean covers(Block block) throws ReflectiveOperationException {
            Plugin plugin = enabled("WorldGuard");
            if (plugin == null) {
                return false;
            }
            if (size == null) {
                resolve(plugin.getClass().getClassLoader());
            }
            Object regions = manager.invoke(container, adapt.invoke(null, block.getWorld()));
            return regions != null && (int) size.invoke(applicable.invoke(regions,
                    at.invoke(null, block.getX(), block.getY(), block.getZ()))) > 0;
        }

        private void resolve(ClassLoader loader) throws ReflectiveOperationException {
            Class<?> guard = Class.forName("com.sk89q.worldguard.WorldGuard", true, loader);
            Class<?> vector = Class.forName("com.sk89q.worldedit.math.BlockVector3", true, loader);
            Method platform = guard.getMethod("getPlatform");
            Method getContainer = platform.getReturnType().getMethod("getRegionContainer");
            container = getContainer.invoke(platform.invoke(guard.getMethod("getInstance").invoke(null)));
            adapt = Class.forName("com.sk89q.worldedit.bukkit.BukkitAdapter", true, loader)
                    .getMethod("adapt", World.class);
            manager = getContainer.getReturnType().getMethod("get",
                    Class.forName("com.sk89q.worldedit.world.World", true, loader));
            at = vector.getMethod("at", int.class, int.class, int.class);
            applicable = manager.getReturnType().getMethod("getApplicableRegions", vector);
            size = applicable.getReturnType().getMethod("size");
        }
    }

}
