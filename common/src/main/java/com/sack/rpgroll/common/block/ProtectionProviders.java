package com.sack.rpgroll.common.block;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.List;
import java.util.logging.Level;

/** APIs opcionales de permisos de los proveedores que documenta la Lib. */
final class ProtectionProviders {

    private static final List<String> PROVIDERS = List.of("GriefPrevention", "WorldGuard", "Towny");

    private ProtectionProviders() {}

    static boolean askedByApi(String plugin) {
        return PROVIDERS.contains(plugin);
    }

    static boolean allows(BlockPermissionEvent query) {
        for (String name : PROVIDERS) {
            Plugin provider = Bukkit.getPluginManager().getPlugin(name);
            if (provider == null || !provider.isEnabled()) {
                continue;
            }
            try {
                if (!allows(provider, name, query)) {
                    return false;
                }
            } catch (ReflectiveOperationException | LinkageError | RuntimeException failure) {
                Bukkit.getLogger().log(Level.WARNING, "No se pudo consultar la protección de " + name, failure);
                return false;
            }
        }
        return true;
    }

    private static boolean allows(Plugin provider, String name, BlockPermissionEvent query)
            throws ReflectiveOperationException {
        Player player = query.getPlayer();
        Block block = query.getBlock();
        Location location = block.getLocation();
        Material material = query.material();
        boolean place = query.action() == BlockPermissionEvent.Action.PLACE;
        Class<?> type = provider.getClass();
        return switch (name) {
            case "GriefPrevention" -> place
                    ? type.getMethod("allowBuild", Player.class, Location.class, Material.class)
                            .invoke(provider, player, location, material) == null
                    : type.getMethod("allowBreak", Player.class, Block.class, Location.class)
                            .invoke(provider, player, block, location) == null;
            case "WorldGuard" -> {
                var protection = type.getMethod("createProtectionQuery").invoke(provider);
                yield place
                        ? (boolean) protection.getClass().getMethod("testBlockPlace", Object.class, Location.class,
                                Material.class).invoke(protection, player, location, material)
                        : (boolean) protection.getClass().getMethod("testBlockBreak", Object.class, Block.class)
                                .invoke(protection, player, block);
            }
            case "Towny" -> townyAllows(type.getClassLoader(), player, location, material, place);
            default -> throw new IllegalArgumentException(name);
        };
    }

    private static boolean townyAllows(ClassLoader loader, Player player, Location location, Material material,
            boolean place) throws ReflectiveOperationException {
        Class<?> apiType = loader.loadClass("com.palmergames.bukkit.towny.TownyAPI");
        Object api = apiType.getMethod("getInstance").invoke(null);
        if (!(boolean) apiType.getMethod("isTownyWorld", World.class).invoke(api, location.getWorld())) {
            return true;
        }

        Class<?> action = loader.loadClass("com.palmergames.bukkit.towny.object.TownyPermission$ActionType");
        Object value = action.getField(place ? "BUILD" : "DESTROY").get(null);
        Class<?> cache = loader.loadClass("com.palmergames.bukkit.towny.utils.PlayerCacheUtil");
        return (boolean) cache.getMethod("getCachePermission", Player.class, Location.class, Material.class, action)
                .invoke(null, player, location, material, value);
    }
}
