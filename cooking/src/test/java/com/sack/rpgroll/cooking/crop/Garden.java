package com.sack.rpgroll.cooking.crop;

import com.sack.rpgroll.cooking.crop.Climate.Damp;
import com.sack.rpgroll.cooking.crop.Climate.Heat;
import com.sack.rpgroll.cooking.item.Live;
import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.plan.Bundled;
import com.sack.rpgroll.cooking.station.World;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

import static com.sack.rpgroll.cooking.registry.Fixture.own;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Un huerto simulado: el mundo de las estaciones con el servicio de cultivos. */
public final class Garden {

    public final World world;
    final ItemStack[] bag = new ItemStack[36];
    final PlayerInventory inventory = Live.inventory(bag);
    final Player player;
    final Map<Block, String> looks = new HashMap<>();
    /** Un bloque que falla al mirarlo. */
    Block broken;
    public Climate climate = new Climate(Heat.TEMPERATE, Damp.NORMAL);
    public boolean wet = true;
    boolean lit = true;
    boolean night;
    boolean shallow = true;
    /** Si las plantas nuevas van sobre la alfombra, que el juego quita con cualquier cambio al lado. */
    boolean fragile;
    boolean protectedLand;
    double farmer;
    boolean growAllowed = true;
    public static final CropService.Advanced ALL = new CropService.Advanced(true, true, true, true, true);
    public CropService.Settings settings = new CropService.Settings(144_000, 256, ALL);
    /** Bloques que son maceta. */
    final java.util.Set<Block> planters = new java.util.HashSet<>();
    public boolean trellis;
    public boolean sheltered;
    public Season season;
    CropRepository repository;
    public CropService service;

    Garden() {
        this(new World());
    }

    public Garden(World world) {
        this.world = world;
        player = world.player(inventory);
        world.content = Bundled.get();
        org.mockito.Mockito.when(world.world.getMaxHeight()).thenReturn(320);
        restart();
    }

    void restart() {
        looks.clear();
        repository = new CropRepository();
        service = new CropService(() -> world.service.kitchen(), repository, new Skin(), new Ground(),
                (p, block) -> !protectedLand, (p, block, item) -> !protectedLand, (sapling, cells) -> {
                    if (growAllowed) {
                        cells.forEach(Block::setType);
                    }
                    return growAllowed;
                }, new Random(5), () -> settings, p -> farmer);
        service.load(world.chunk);
    }

    private final class Skin implements CropSkin {
        @Override
        public void show(Block block, String look) {
            block.setType(Material.TRIPWIRE);
            looks.put(block, look);
        }

        @Override
        public boolean shows(Block block, String look) {
            if (block.equals(broken)) {
                throw new IllegalStateException("prueba");
            }
            return look.equals(looks.get(block));
        }

        @Override
        public boolean carries(Block block) {
            return block.getType() == Material.TRIPWIRE;
        }

        @Override
        public boolean onlyOurs(Block block) {
            return carries(block);
        }

        @Override
        public boolean fragile(Block block) {
            return fragile && carries(block);
        }

        @Override
        public void clear(Block block) {
            block.setType(Material.AIR);
            looks.remove(block);
        }

        @Override
        public void forget(Block block) {
            looks.remove(block);
        }
    }

    private final class Ground implements CropService.Ground {
        @Override
        public Climate climate(Block block) {
            return climate;
        }

        @Override
        public boolean wet(Block soil) {
            return wet;
        }

        @Override
        public boolean planter(Block soil) {
            return planters.contains(soil);
        }

        @Override
        public boolean trellis(Block plant) {
            return trellis;
        }

        @Override
        public boolean sheltered(Block plant) {
            return sheltered;
        }

        @Override
        public Season season(Block plant) {
            return season;
        }

        @Override
        public String biome(Block block) {
            return "plains";
        }

        @Override
        public boolean lit(Block block, Crop.Light light) {
            return switch (light) {
                case SUN -> lit;
                case DARK -> !lit;
                case NIGHT -> night;
                case ANY -> true;
            };
        }

        @Override
        public boolean shallow(Block water) {
            return shallow;
        }
    }

    public static Crop crop(String id) {
        return Bundled.get().crop(id).orElseThrow();
    }

    /** La tierra de esa columna, ya labrada; un árbol la quiere igual. */
    Block soil(int x, int z) {
        Block soil = world.block(x, 63, z);
        if (soil.getType() == Material.AIR) {
            soil.setType(Material.FARMLAND);
        }
        return soil;
    }

    CropService.Result sow(String crop, int x, int z) {
        return service.plant(player, soil(x, z), crop(crop), seeds(crop, 1));
    }

    static ItemStack seeds(String crop, int amount) {
        return Live.stack(crop(crop).seed(), amount);
    }

    public Block plant(String crop) {
        assertEquals(CropService.Result.OK, sow(crop, 4, 4));
        return above(soil(4, 4));
    }

    static Block above(Block block) {
        return block.getRelative(BlockFace.UP);
    }

    public void run(int ticks) {
        for (int i = 0; i < ticks; i += 100) {
            world.time += 100;
            for (int n = 0; n < 100; n++) {
                service.tick();
            }
        }
    }

    public Plant at(Block block) {
        return service.at(block).orElseThrow().plant();
    }

    int bag(String id) {
        ItemRef ref = own(id);
        return Live.count(bag).getOrDefault(ref, 0);
    }

    int dropped(String id) {
        return Live.count(world.dropped.toArray(ItemStack[]::new)).getOrDefault(own(id), 0);
    }
}
