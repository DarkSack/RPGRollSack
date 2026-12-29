package com.sack.rpgroll.cooking.crop;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.TreeType;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Levelled;
import org.bukkit.block.data.type.Farmland;
import org.bukkit.block.data.type.Leaves;
import org.bukkit.event.world.StructureGrowEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Lo que una planta mira en el mundo de verdad. */
public final class WorldGround implements CropService.Ground {

    /** El del bioma, sin contar la altura: en una colina de sabana los cultivos de sabana van igual de bien. */
    @Override
    public Climate climate(Block b) {
        return Climate.of(b.getWorld().getTemperature(b.getX(), b.getY(), b.getZ()), b.getWorld().getHumidity(b.getX(), b.getY(), b.getZ()));
    }

    @Override
    public boolean wet(Block soil) {
        return soil.getBlockData() instanceof Farmland land && land.getMoisture() > 0;
    }

    /** La del cielo cuenta también de noche, como en los cultivos de Minecraft. */
    @Override
    public boolean lit(Block block, Crop.Light light) {
        boolean sky = block.getLightFromSky() >= CropService.MIN_LIGHT;
        boolean lit = sky || block.getLightFromBlocks() >= CropService.MIN_LIGHT;
        return switch (light) {
            case SUN -> lit;
            case DARK -> !lit;
            case NIGHT -> sky && night(block.getWorld().getTime());
            case ANY -> true;
        };
    }

    /** De cuando se puede dormir a cuando amanece. */
    static boolean night(long time) {
        return time >= 12_542 && time < 23_460;
    }

    @Override
    public boolean shallow(Block water) {
        return water.getBlockData() instanceof Levelled level && level.getLevel() == 0
                && water.getRelative(BlockFace.DOWN).isSolid() && !water.getRelative(BlockFace.UP).isLiquid();
    }

    @Override
    public String biome(Block block) {
        return block.getBiome().getKey().getKey();
    }

    /** Pregunta con el evento de los árboles, que es el que escuchan los plugins que protegen el terreno. */
    public static boolean grow(Block sapling, Map<Block, Material> cells) {
        List<BlockState> states = new ArrayList<>();
        cells.forEach((block, material) -> {
            BlockData data = material.createBlockData();
            if (data instanceof Leaves leaves) {
                leaves.setPersistent(true);
            }
            BlockState state = block.getState();
            state.setBlockData(data);
            states.add(state);
        });
        StructureGrowEvent event = new StructureGrowEvent(sapling.getLocation(), TreeType.TREE, false, null, states);
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled() || states.size() < cells.size()) {
            return false;
        }
        states.forEach(state -> state.update(true, false));
        return true;
    }
}
