package com.sack.rpgroll.structures.catalog;

import com.sack.rpgroll.common.structure.BlockSource;
import com.sack.rpgroll.common.structure.SourceBlock;
import com.sack.rpgroll.structures.api.BuiltStructure;
import com.sack.rpgroll.structures.api.StructureModule;
import com.sack.rpgroll.structures.config.CategorySettings;
import com.sack.rpgroll.structures.config.WorkbenchSettings;
import com.sack.rpgroll.structures.module.FarmModule;
import com.sack.rpgroll.structures.module.MobFarmModule;
import com.sack.rpgroll.structures.module.ParcelModule;
import com.sack.rpgroll.structures.workbench.WorkbenchTier;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Las cinco estructuras de fábrica cargan sin problemas con el categories.yml y el workbench.yml de fábrica. El
 * .nbt real solo lo lee un servidor (StructureManager): su tamaño y la casilla del spawner los comprueba
 * structures/models/estructuras.py, y la construcción, el banco.
 */
class BundledStructuresTest {

    @TempDir File data;

    private static YamlConfiguration resource(String path) throws Exception {
        try (InputStream in = BundledStructuresTest.class.getClassLoader().getResourceAsStream(path)) {
            assertNotNull(in, "falta " + path);
            return YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
    }

    /** Solo la validación del YAML: la del esquemático necesita los BlockData del servidor. */
    private static StructureModule configOnly(StructureModule m) {
        return new StructureModule() {
            public String type() { return m.type(); }
            public List<Problem> validate(ConfigurationSection c) { return m.validate(c); }
            public void onBuilt(BuiltStructure b) { }
            public void onRemoved(BuiltStructure b) { }
        };
    }

    @Test
    void defaultsLoadCleanly() throws Exception {
        DefaultContent.install(data, DefaultContent.IDS,
                p -> BundledStructuresTest.class.getClassLoader().getResourceAsStream(p));
        var workbench = WorkbenchSettings.from(resource("workbench.yml"), w -> fail(w), m -> true);
        Map<WorkbenchTier, WorkbenchSettings.Size> sizes = new java.util.EnumMap<>(WorkbenchTier.class);
        for (WorkbenchTier t : WorkbenchTier.values()) {
            sizes.put(t, workbench.tiers().get(t).maxSize());
        }
        var farm = new FarmModule();
        var parcel = new ParcelModule(h -> true, h -> null, (h, why) -> { }, null, Runnable::run, (u, k) -> { },
                Logger.getAnonymousLogger());
        var mobs = new MobFarmModule(n -> null, () -> false, () -> null);
        var result = StructureLoader.load(new File(data, "structures"), new File(data, "schematics"),
                CategorySettings.from(resource("categories.yml"), w -> fail(w)), sizes,
                id -> Material.matchMaterial(id) != null,
                f -> box(sizes.get(WorkbenchTier.CONSTRUCTOR)),
                type -> Optional.of(configOnly(switch (type) {
                    case "farm" -> farm;
                    case "parcel" -> parcel;
                    case "mob_farm" -> mobs;
                    default -> throw new AssertionError(type);
                })));
        assertEquals(List.of(), result.problems());
        Map<String, String> expected = Map.of("casa_madera", "casas/CONSTRUCTOR",
                "granja_cultivos", "granjas_auto/CONSTRUCTOR", "parcela", "parcelas/CONSTRUCTOR",
                "granja_zombis", "granjas_mobs/INGENIERO", "torre_piedra", "decoracion/INGENIERO");
        assertEquals(5, result.valid().size());
        for (StructureDefinition d : result.valid()) {
            assertEquals(expected.get(d.id()), d.category() + "/" + d.tier(), d.id());
            assertEquals("rpgroll_structures:structure/" + d.id(), d.iconModel());
            assertFalse(d.materials().isEmpty(), d.id() + " sin materiales");
        }
    }

    private static BlockSource box(WorkbenchSettings.Size s) {
        return new BlockSource() {
            public int width() { return s.width(); }
            public int height() { return s.height(); }
            public int length() { return s.length(); }
            public List<SourceBlock> blocks() { return List.of(new SourceBlock(0, 0, 0, null, null)); }
        };
    }
}
