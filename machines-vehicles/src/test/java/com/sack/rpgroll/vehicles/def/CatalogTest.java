package com.sack.rpgroll.vehicles.def;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class CatalogTest {
    static final Path RES = Path.of("src/main/resources");
    @TempDir Path dir;

    static Catalog stock() {
        return Catalog.load(RES.resolve("vehicles"), RES.resolve("modules"));
    }

    @Test void theStockFilesAreRight() {
        Catalog c = stock();
        assertEquals(List.of(), c.problems());
        VehicleDef v = c.vehicles().get("light_drill");
        assertEquals(200_000, v.battery());
        assertEquals(18, v.storage());
        assertEquals(6, v.forward());
        assertEquals(3, c.modules().get("drill_light").stat("hardness", 0));
        assertEquals(7, c.modules().size());
        assertFalse(SlotType.BOOST.required() || v.defaults().containsKey(SlotType.BOOST));
        c.modules().values().forEach(m -> assertEquals(Optional.empty(), c.incompatible(v, m.slot(), m), m.id()));
    }

    @Test void aModuleThatDoesNotFitSaysWhy() {
        Catalog c = stock();
        VehicleDef v = c.vehicles().get("light_drill");
        ModuleDef drill = c.modules().get("drill_light");
        assertEquals(Optional.of("slot"), c.incompatible(v, SlotType.MOTION, drill));
        ModuleDef big = new ModuleDef("x", SlotType.FRONT, ModuleDef.Size.LARGE, 1, List.of(), java.util.Map.of());
        assertEquals(Optional.of("size"), c.incompatible(v, SlotType.FRONT, big));
    }

    @Test void aBrokenFileIsSkippedAndTheRestStay() throws IOException {
        Path v = Files.createDirectories(dir.resolve("vehicles")), m = Files.createDirectories(dir.resolve("modules"));
        try (var s = Files.list(RES.resolve("modules"))) {
            for (Path p : s.toList()) Files.copy(p, m.resolve(p.getFileName().toString()));
        }
        String good = Files.readString(RES.resolve("vehicles/light_drill.yml"));
        Files.writeString(v.resolve("light_drill.yml"), good);
        Files.writeString(v.resolve("no_battery.yml"), good.replace("battery: 200000", ""));
        Files.writeString(v.resolve("huge.yml"), good.replace("storage: 18", "storage: 900"));
        Files.writeString(v.resolve("bad_module.yml"), good.replace("front: drill_light", "front: nothing"));
        Files.writeString(m.resolve("broken.yml"), "slot: [");
        Catalog c = Catalog.load(v, m);
        assertEquals(java.util.Set.of("light_drill"), c.vehicles().keySet());
        assertEquals(4, c.problems().size(), c.problems().toString());
    }
}
