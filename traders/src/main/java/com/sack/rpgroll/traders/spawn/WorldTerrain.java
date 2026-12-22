package com.sack.rpgroll.traders.spawn;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import org.bukkit.Fluid;
import org.bukkit.HeightMap;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.generator.structure.GeneratedStructure;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;

/** El terreno de un mundo de verdad. */
public record WorldTerrain(World world, Builds builds) implements Terrain {

    private static final Set<Material> BAD_FLOOR = EnumSet.of(Material.MAGMA_BLOCK, Material.CACTUS,
            Material.POINTED_DRIPSTONE, Material.CAMPFIRE, Material.SOUL_CAMPFIRE);
    private static final Set<Material> BAD_SPACE = EnumSet.of(Material.FIRE, Material.SOUL_FIRE, Material.COBWEB,
            Material.POWDER_SNOW, Material.SWEET_BERRY_BUSH, Material.WITHER_ROSE, Material.NETHER_PORTAL,
            Material.END_PORTAL, Material.END_GATEWAY);

    @Override
    public boolean loaded(int x, int z) {
        return world.isChunkLoaded(x >> 4, z >> 4);
    }

    @Override
    public int minY() {
        return world.getMinHeight();
    }

    @Override
    public int maxY() {
        return world.getMaxHeight() - 1;
    }

    @Override
    public int highestY(int x, int z) {
        return world.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
    }

    @Override
    public boolean roofed() {
        return world.hasCeiling();
    }

    @Override
    public boolean floor(int x, int y, int z) {
        Material m = world.getBlockAt(x, y, z).getType();
        return m.isSolid() && m.isOccluding() && !BAD_FLOOR.contains(m) && !Tag.LEAVES.isTagged(m)
                || m == Material.DIRT_PATH || m == Material.SOUL_SAND;
    }

    @Override
    public boolean free(int x, int y, int z) {
        Block b = world.getBlockAt(x, y, z);
        return b.isPassable() && world.getFluidData(x, y, z).getFluidType() == Fluid.EMPTY
                && !BAD_SPACE.contains(b.getType());
    }

    @Override
    public int light(int x, int y, int z) {
        return world.getBlockAt(x, y, z).getLightLevel();
    }

    @Override
    public int skyLight(int x, int y, int z) {
        return world.getBlockAt(x, y, z).getLightFromSky();
    }

    @Override
    public boolean inStructure(int x, int y, int z, Set<String> ids) {
        for (GeneratedStructure s : world.getStructures(x >> 4, z >> 4)) {
            if (ids.contains(key(s)) && s.getBoundingBox().contains(x + 0.5, y + 0.5, z + 0.5)) {
                return true;
            }
        }
        return builds.at(world.getName(), x, y, z, ids);
    }

    /** Las de Minecraft en los chunks cargados a {@code radius} bloques, y las construidas por jugadores. */
    Set<String> structuresNear(int x, int z, int radius) {
        Set<String> out = new HashSet<>(builds.near(world.getName(), x, z, radius));
        for (int cx = x - radius >> 4; cx <= x + radius >> 4; cx++) {
            for (int cz = z - radius >> 4; cz <= z + radius >> 4; cz++) {
                if (world.isChunkLoaded(cx, cz)) {
                    world.getStructures(cx, cz).forEach(s -> out.add(key(s)));
                }
            }
        }
        return out;
    }

    private static String key(GeneratedStructure s) {
        var key = RegistryAccess.registryAccess().getRegistry(RegistryKey.STRUCTURE).getKey(s.getStructure());
        return key == null ? "" : key.toString();
    }
}
