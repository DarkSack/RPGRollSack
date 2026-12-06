package com.sack.rpgroll.utilities.block;

import com.sack.rpgroll.utilities.energy.CableType;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.energy.generator.FuelGenerator;
import com.sack.rpgroll.utilities.recipe.TableType;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;

/** Bloques de prueba: el texto pasa por {@link BlockFile#parse}, como un archivo de blocks/. */
public final class TestBlocks {
    private TestBlocks() {}

    /** Lanza si el archivo se omitiría, con el motivo. */
    public static BlockDef def(String id, String yaml) {
        YamlConfiguration y = new YamlConfiguration();
        try {
            y.loadFromString(yaml);
        } catch (InvalidConfigurationException e) {
            throw new IllegalArgumentException(e);
        }
        return parse(id, y);
    }

    /** El archivo de serie de la base, {@code src/main/resources/blocks/<id>.yml}. */
    public static BlockDef stock(String id) {
        return parse(id, YamlConfiguration.loadConfiguration(new File("src/main/resources/blocks/" + id + ".yml")));
    }

    /** El cable de serie de ese nivel. */
    public static CableType cable(int tier) {
        String id = "energy_cable_t" + tier;
        return new CableType(def(id, "{type: cable, tier: " + tier + "}"), EnergyConfig.DEFAULTS, () -> BlockLook.of(id));
    }

    /** El generador de carbón de serie, con las cifras de hoy. */
    public static FuelGenerator coal() {
        return new FuelGenerator(def("gen_coal",
                "{type: generator_fuel, tier: 1, re-per-tick: 20, fuels: {COAL: 1600, CHARCOAL: 1600, COAL_BLOCK: 16000}}"),
                EnergyConfig.DEFAULTS, () -> BlockLook.of("gen_coal"));
    }

    /** La mesa de serie de ese nivel, con su fondo de serie. */
    public static TableType table(int tier) {
        String id = TableType.id(tier);
        return new TableType(def(id, "{type: table, tier: " + tier + "}"), EnergyConfig.DEFAULTS,
                () -> BlockLook.generic("table", tier, false));
    }

    private static BlockDef parse(String id, YamlConfiguration y) {
        BlockFile.Result r = BlockFile.parse(id, y, t -> EnergyConfig.DEFAULTS.tier(t).capacity());
        if (r.reason() != null) throw new IllegalArgumentException(id + ": " + r.reason());
        return r.def();
    }
}
