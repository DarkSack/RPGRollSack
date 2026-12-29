package com.sack.rpgroll.cooking.crop;

import com.sack.rpgroll.cooking.model.StationKind;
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
import java.util.function.Function;
import java.util.function.Predicate;

/** Lo que una planta mira en el mundo de verdad. */
public final class WorldGround implements CropService.Ground {

    private static final List<BlockFace> SIDES = List.of(BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST);

    private final Function<Block, StationKind> station;
    private final Predicate<Block> sheltered;
    private final Function<Block, Season> season;

    /**
     * @param station   la estación de ese bloque, o null
     * @param sheltered si está dentro de un invernadero
     * @param season    la estación del año, o null
     */
    public WorldGround(Function<Block, StationKind> station, Predicate<Block> sheltered, Function<Block, Season> season) {
        this.station = station;
        this.sheltered = sheltered;
        this.season = season;
    }

    @Override
    public boolean planter(Block soil) {
        return station.apply(soil) == StationKind.PLANTER;
    }

    @Override
    public boolean trellis(Block plant) {
        return SIDES.stream().anyMatch(side -> station.apply(plant.getRelative(side)) == StationKind.TRELLIS);
    }

    @Override
    public boolean sheltered(Block plant) {
        return sheltered.test(plant);
    }

    @Override
    public Season season(Block plant) {
        return season.apply(plant);
    }

    /** Qué es ese bloque para un invernadero. */
    public static Greenhouse.Cell cell(Block block, Predicate<Block> isStation) {
        if (!block.getWorld().isChunkLoaded(block.getX() >> 4, block.getZ() >> 4)) {
            return Greenhouse.Cell.UNLOADED;
        }
        Material type = block.getType();
        if (type.isAir()) {
            return Greenhouse.Cell.EMPTY;
        }
        String name = type.name();
        if (name.endsWith("GLASS") || name.endsWith("GLASS_PANE")) {
            return Greenhouse.Cell.GLASS;
        }
        if (CropService.isSoil(type) || type == Material.WATER || type == Material.LAVA) {
            return Greenhouse.Cell.SOIL;
        }
        boolean shuts = type.isOccluding() || name.endsWith("DOOR") || name.endsWith("_STAIRS") || name.endsWith("_SLAB");
        return shuts && !isStation.test(block) ? Greenhouse.Cell.WALL : Greenhouse.Cell.EMPTY;
    }

    /** El del bioma, sin contar la altura: en una colina de sabana los cultivos de sabana van igual de bien. */
    @Override
    public Climate climate(Block b) {
        return Climate.of(b.getWorld().getTemperature(b.getX(), b.getY(), b.getZ()), b.getWorld().getHumidity(b.getX(), b.getY(), b.getZ()));
    }

    @Override
    public boolean wet(Block soil) {
        return soil.getBlockData() instanceof Farmland land && land.getMoisture() > 0 || planter(soil);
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
