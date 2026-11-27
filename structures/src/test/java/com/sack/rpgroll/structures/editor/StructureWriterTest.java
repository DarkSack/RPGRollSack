package com.sack.rpgroll.structures.editor;

import com.sack.rpgroll.common.structure.BlockSource;
import com.sack.rpgroll.common.structure.SourceBlock;
import com.sack.rpgroll.structures.catalog.MaterialSpec;
import com.sack.rpgroll.structures.catalog.StructureDefinition;
import com.sack.rpgroll.structures.catalog.StructureLoader;
import com.sack.rpgroll.structures.config.CategorySettings;
import com.sack.rpgroll.structures.config.WorkbenchSettings.Size;
import com.sack.rpgroll.structures.workbench.WorkbenchTier;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class StructureWriterTest {

    @TempDir File dir;

    static final Map<WorkbenchTier, Size> MAX = Map.of(
            WorkbenchTier.CONSTRUCTOR, new Size(16, 16, 16),
            WorkbenchTier.INGENIERO, new Size(32, 32, 32),
            WorkbenchTier.ARQUITECTO, new Size(64, 96, 64));

    static BlockSource box(File f) {
        List<SourceBlock> one = List.of(new SourceBlock(0, 0, 0, null, null));
        return new BlockSource() {
            public int width() { return 3; }
            public int height() { return 2; }
            public int length() { return 3; }
            public List<SourceBlock> blocks() { return one; }
        };
    }

    StructureLoader.LoadResult load(File structures, File schematics) {
        return StructureLoader.load(structures, schematics, CategorySettings.from(new YamlConfiguration(), w -> {}),
                MAX, id -> true, StructureWriterTest::box);
    }

    @Test void draftLoadsBackAsADraftWithTheSameTierAndMaterials() throws IOException {
        File structures = new File(dir, "structures"), schematics = new File(dir, "schematics");
        structures.mkdirs();
        schematics.mkdirs();
        Files.writeString(new File(schematics, "choza.nbt").toPath(), "x");
        Map<String, Integer> mats = new LinkedHashMap<>();
        mats.put("minecraft:oak_planks", 40);
        mats.put("minecraft:oak_door", 1);
        StructureWriter.draft("choza", "choza.nbt", mats, 2, "casas").save(new File(structures, "choza.yml"));

        var r = load(structures, schematics);
        assertEquals(List.of(), r.problems());
        StructureDefinition d = r.valid().getFirst();
        assertTrue(d.draft());
        assertEquals(WorkbenchTier.INGENIERO, d.tier());
        assertEquals(mats, d.materials().stream()
                .collect(Collectors.toMap(MaterialSpec::key, MaterialSpec::amount, (a, b) -> a, LinkedHashMap::new)));
    }

    @Test void publishOnlyTurnsTheDraftOff() throws IOException {
        File yml = new File(dir, "choza.yml");
        String body = "# a mano\nname: {es: Choza}\ndraft: true\ntier: 1\n";
        Files.writeString(yml.toPath(), body);
        StructureWriter.publish(yml);
        assertEquals(body.replace("draft: true", "draft: false"), Files.readString(yml.toPath()));
    }

    @Test void tierIsTheSmallestThatHoldsItTurnedOrNot() {
        assertEquals(Optional.of(WorkbenchTier.CONSTRUCTOR), StructureWriter.tierFor(new Size(16, 16, 16), MAX));
        assertEquals(Optional.of(WorkbenchTier.INGENIERO), StructureWriter.tierFor(new Size(20, 5, 3), MAX));
        assertEquals(Optional.of(WorkbenchTier.ARQUITECTO), StructureWriter.tierFor(new Size(10, 90, 10), MAX));
        assertEquals(Optional.of(WorkbenchTier.ARQUITECTO), StructureWriter.tierFor(new Size(40, 5, 64), MAX));
        assertEquals(Optional.empty(), StructureWriter.tierFor(new Size(65, 5, 65), MAX));
    }
}
