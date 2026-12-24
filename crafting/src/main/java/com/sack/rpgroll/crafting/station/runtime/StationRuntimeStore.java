package com.sack.rpgroll.crafting.station.runtime;

import com.sack.rpgroll.common.yaml.YamlSaver;
import com.sack.rpgroll.crafting.station.CustomStation;
import com.sack.rpgroll.crafting.station.CustomStationManager;

import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Logger;
import java.util.function.Predicate;

/**
 * Persiste cada {@link StationRuntime} activo en su propio archivo plano
 * (mismo patrón "una entidad, un YAML" que el resto del ecosistema) bajo
 * {@code station-instances/<world>_<x>_<y>_<z>.yml}, para sobrevivir un
 * reinicio del servidor sin perder progreso ni contenido del inventario.
 */
public class StationRuntimeStore {

    private final File folder;
    private final CustomStationManager stationManager;
    private final Logger logger;

    public StationRuntimeStore(File dataFolder, CustomStationManager stationManager, Logger logger) {
        this.folder = new File(dataFolder, "station-instances");
        this.stationManager = stationManager;
        this.logger = logger;
    }

    public void save(StationRuntime runtime) {

        YamlConfiguration config = new YamlConfiguration();
        config.set("station-id", runtime.stationDefId());
        config.set("world", runtime.world());
        config.set("x", runtime.x());
        config.set("y", runtime.y());
        config.set("z", runtime.z());
        config.set("active-recipe-id", runtime.activeRecipeId());
        config.set("progress-ticks", runtime.progressTicks());
        config.set("fuel-ticks-remaining", runtime.fuelTicksRemaining());
        config.set("last-player-id", runtime.lastPlayerId() != null ? runtime.lastPlayerId().toString() : null);
        config.set("tier", runtime.tier());

        ItemStack[] contents = runtime.inventory().getContents();
        for (int i = 0; i < contents.length; i++) {
            if (contents[i] != null) {
                config.set("inventory." + i, contents[i]);
            }
        }

        List<ItemStack> consumed = runtime.consumedForCurrentRecipe();
        for (int i = 0; i < consumed.size(); i++) {
            config.set("consumed-for-current-recipe." + i, consumed.get(i));
        }

        try {
            folder.mkdirs();
            YamlSaver.save(config, new File(folder, fileName(runtime.world(), runtime.x(), runtime.y(), runtime.z())));
        } catch (IOException e) {
            logger.warning("✘ No se pudo guardar la estación en " + runtime.key() + ": " + e.getMessage());
        }
    }

    public void delete(String world, int x, int y, int z) {
        new File(folder, fileName(world, x, y, z)).delete();
    }

    /** Las de los mundos que ya están cargados. */
    public List<StationRuntime> loadAll() {
        return load(world -> Bukkit.getWorld(world) != null);
    }

    public List<StationRuntime> loadWorld(String name) {
        return load(name::equals);
    }

    /** El de la estación, o el que pida lo que guarda si se le quitaron filas: lo de más se perdía. */
    static int sizeFor(int configured, int lastSlot) {
        return Math.max(configured, (lastSlot / 9 + 1) * 9);
    }

    private List<StationRuntime> load(Predicate<String> worlds) {

        List<StationRuntime> runtimes = new ArrayList<>();

        File[] files = folder.listFiles((dir, name) -> name.endsWith(".yml"));
        if (files == null) {
            return runtimes;
        }

        for (File file : files) {

            YamlConfiguration config = YamlConfiguration.loadConfiguration(file);
            String stationDefId = config.getString("station-id");
            String world = config.getString("world");

            if (stationDefId == null || world == null) {
                continue;
            }

            Optional<CustomStation> def = stationManager.get(stationDefId);
            if (def.isEmpty()) {
                logger.warning("✘ Estación instanciada en '" + world + "' apunta a un station-id inexistente ('"
                        + stationDefId + "'), se ignora: " + file.getName());
                continue;
            }

            if (!worlds.test(world)) {
                continue;
            }

            int x = config.getInt("x");
            int y = config.getInt("y");
            int z = config.getInt("z");

            var stored = config.getConfigurationSection("inventory");
            int lastSlot = stored == null ? -1 : stored.getKeys(false).stream().filter(key -> key.matches("\\d{1,2}"))
                    .mapToInt(Integer::parseInt).filter(slot -> slot < 54).max().orElse(-1);
            StationRuntime runtime = new StationRuntime(stationDefId, world, x, y, z,
                    sizeFor(def.get().inventorySize(), lastSlot), def.get().guiTitle());

            runtime.setLastPlayerId(config.getString("last-player-id") != null
                    ? UUID.fromString(config.getString("last-player-id")) : null);
            runtime.setTier(config.getInt("tier", 1));

            String activeRecipeId = config.getString("active-recipe-id");
            if (activeRecipeId != null) {
                runtime.startRecipe(activeRecipeId);
                runtime.setProgressTicks(config.getInt("progress-ticks", 0));

                List<ItemStack> consumed = new ArrayList<>();
                var consumedSection = config.getConfigurationSection("consumed-for-current-recipe");
                if (consumedSection != null) {
                    for (String key : consumedSection.getKeys(false)) {
                        ItemStack item = config.getItemStack("consumed-for-current-recipe." + key);
                        if (item != null) {
                            consumed.add(item);
                        }
                    }
                }
                runtime.setConsumedForCurrentRecipe(consumed);
            }

            runtime.addFuelTicks(config.getInt("fuel-ticks-remaining", 0));

            var inventorySection = config.getConfigurationSection("inventory");
            if (inventorySection != null) {
                for (String slotKey : inventorySection.getKeys(false)) {
                    try {
                        int slot = Integer.parseInt(slotKey);
                        ItemStack item = config.getItemStack("inventory." + slotKey);
                        if (slot >= 0 && slot < runtime.inventory().getSize()) {
                            runtime.inventory().setItem(slot, item);
                        }
                    } catch (NumberFormatException ignored) {
                        // clave de slot corrupta — se ignora ese ítem puntual
                    }
                }
            }

            runtimes.add(runtime);
        }

        return runtimes;
    }

    private String fileName(String world, int x, int y, int z) {
        return world + "_" + x + "_" + y + "_" + z + ".yml";
    }

}
