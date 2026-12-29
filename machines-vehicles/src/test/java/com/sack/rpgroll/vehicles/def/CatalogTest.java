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
        assertEquals(64, c.vehicles().size());
        assertFalse(SlotType.BOOST.required() || v.defaults().containsKey(SlotType.BOOST));
        // Todo módulo va en alguna máquina y toda máquina sale con luces delante y detrás
        c.modules().values().forEach(m -> assertTrue(c.vehicles().values().stream().anyMatch(x -> Catalog.incompatible(x, m).isEmpty()), m.id()));
        c.vehicles().values().forEach(x -> assertTrue(x.defaults().keySet().containsAll(List.of(SlotType.LIGHTS_FRONT, SlotType.LIGHTS_REAR)), x.id()));
    }

    @Test void aCarHasSeatsAColourAndOnlyRoadWheels() {
        Catalog c = stock();
        VehicleDef v = c.vehicles().get("sedan");
        assertEquals(3, v.seats().size());
        assertEquals(new VehicleDef.Seat(-.475, .5, .19), v.seats().getFirst());
        assertEquals(14, v.forward());
        assertEquals(6, v.offroad());
        assertEquals(0x2f6aa0, v.paint());
        assertEquals(Optional.of("kind"), Catalog.incompatible(v, c.modules().get("wheels_offroad")));
        for (String w : List.of("wheels_street", "wheels_sport", "wheels_rally")) {
            assertEquals(Optional.empty(), Catalog.incompatible(v, c.modules().get(w)));
            assertFalse(Catalog.incompatible(c.vehicles().get("front_loader"), c.modules().get(w)).isEmpty(), w); // ni ellas en una máquina
        }
        VehicleDef other = c.vehicles().get("bulldozer");
        assertTrue(other.seats().isEmpty() && other.offroad() == 0 && other.paint() == -1 && other.horn() == 0);
        assertEquals("crude_oil", c.modules().get("asphalt_drum").work().mix().fluid());
        assertEquals("water", c.modules().get("mixer_drum").work().mix().fluid());
    }

    @Test void aModuleThatDoesNotFitSaysWhy() {
        Catalog c = stock();
        VehicleDef v = c.vehicles().get("light_drill");
        assertEquals(Optional.of("kind"), Catalog.incompatible(v, c.modules().get("blade_dozer")));
        assertEquals(Optional.of("no_slot"), Catalog.incompatible(v, c.modules().get("bucket_precise")));
        assertEquals(Optional.of("size"), Catalog.incompatible(c.vehicles().get("mini_excavator"), c.modules().get("arm_standard")));
        assertEquals(Optional.empty(), Catalog.incompatible(c.vehicles().get("hydraulic_excavator"), c.modules().get("hammer")));
    }

    /** Las de más abajo no se quedan sin aire: con lo de serie, ninguna se calienta sola. */
    @Test void noMachineOverheatsAsItComes() {
        Catalog c = stock();
        c.vehicles().values().forEach(v -> {
            Stats s = Stats.of(v.defaults().values().stream().map(c.modules()::get).toList());
            v.defaults().forEach((slot, id) -> {
                ModuleDef m = c.modules().get(id);
                if (m.work() == null || m.work().type() == Work.Type.CONVERT || m.work().type() == Work.Type.ARM || m.work().type() == Work.Type.DUMP || m.work().type() == Work.Type.SORT) return;
                assertTrue(m.stat("rate", 0) * s.mul("dig-rate") <= v.cooling() + s.sum("cooling"), v.id() + " con " + id);
            });
        });
    }

    @Test void aPlantReadsItsRecipesAndASorterItsReach() throws IOException {
        Path v = Files.createDirectories(dir.resolve("vehicles")), m = Files.createDirectories(dir.resolve("modules"));
        Files.writeString(m.resolve("mill.yml"), "slot: front\nsize: medium\ntier: 2\nwork: {type: process, recipes: [crusher, pulverizer], batch: 6}\n");
        Files.writeString(m.resolve("sorter.yml"), "slot: front\nsize: medium\ntier: 2\nwork: {type: sort, reach: 9}\nstats: {rate: 10}\n");
        Files.writeString(m.resolve("empty.yml"), "slot: front\nsize: medium\ntier: 2\nwork: {type: process}\n");
        Catalog c = Catalog.load(v, m);
        assertEquals(List.of("crusher", "pulverizer"), c.modules().get("mill").work().recipes());
        assertEquals(6, c.modules().get("mill").work().batch());
        assertEquals(9, c.modules().get("sorter").work().boom());
        assertEquals(java.util.Set.of("mill", "sorter"), c.modules().keySet());
        assertEquals(1, c.problems().size());
    }

    @Test void statsAddUpAndTheBoostStaysApart() {
        Catalog c = stock();
        Stats s = Stats.of(java.util.stream.Stream.of("tracks_heavy", "engine_torque", "battery_lithium", "side_tanks", "nitro").map(c.modules()::get).toList());
        assertEquals(500_000, s.sum("battery"));
        assertEquals(1.15 * 1.25, s.mul("dig-rate"), 1e-9);
        assertEquals(.7 * .95, s.mul("speed"), 1e-9);
        assertEquals(0, s.sum("drain"));
        assertTrue(s.has("in-place"));
    }

    @Test void aModuleOfYourOwnNeedsNoTranslationAndATypoIsTold() throws IOException {
        Path v = Files.createDirectories(dir.resolve("vehicles")), m = Files.createDirectories(dir.resolve("modules"));
        Files.writeString(m.resolve("my_engine.yml"), "slot: engine\ntier: 1\nname: {es: Mi motor, en: My engine}\nlore: Corre\nstats: {speed: 1.5}\n");
        Files.writeString(m.resolve("typo.yml"), "slot: engine\ntier: 1\nstats: {sped: 1.5}\n");
        Files.writeString(m.resolve("off.yml"), "enabled: false\n");
        Catalog c = Catalog.load(v, m);
        assertEquals(java.util.Set.of("my_engine"), c.modules().keySet());
        assertEquals("My engine", c.text("my_engine.name", "en"));
        assertEquals("Mi motor", c.text("my_engine.name", "pt_BR"));
        assertEquals("Corre", c.text("my_engine.lore", "en"));
        assertEquals(1, c.problems().size());
        assertTrue(c.problems().getFirst().contains("sped"), c.problems().toString());
    }

    @Test void whatFellsAndWhatTurnsComesFromTheFiles() throws IOException {
        Catalog c = stock();
        assertTrue(c.modules().get("felling_head").work().fell() && c.modules().get("felling_head").work().replant());
        assertTrue(c.modules().get("saw_grapple").work().fell() && !c.modules().get("saw_grapple").work().replant());
        assertEquals(new ModuleDef.Turn(org.bukkit.Material.CHERRY_PLANKS, 4), c.modules().get("sawmill").turns().get(org.bukkit.Material.CHERRY_LOG));
        assertEquals(com.sack.rpgroll.vehicles.vehicle.ArmMode.HAUL, c.vehicles().get("forwarder").arm());
        Path v = Files.createDirectories(dir.resolve("vehicles")), m = Files.createDirectories(dir.resolve("modules"));
        Files.writeString(m.resolve("greedy.yml"), "slot: accessory\ntier: 1\nturns: {OAK_LOG: OAK_PLANKS 64}\n");
        assertTrue(Catalog.load(v, m).problems().getFirst().contains("OAK_LOG"));
    }

    @Test void whatIsPlacedPouredAndMixedComesFromTheFiles() throws IOException {
        Catalog c = stock();
        Work pile = c.modules().get("pile_auger_heavy").work(), pipe = c.modules().get("pipe_plow").work(), drum = c.modules().get("mixer_drum").work();
        assertTrue(pile.once() && pile.swap() && pile.height() == 24 && pile.from() == -24);
        assertTrue(pipe.devices().contains("pipe_*") && pipe.only().empty());
        assertTrue(c.modules().get("blade_laser").work().level() && c.modules().get("pour_hose").work().pour());
        assertEquals(new Work.Mix(java.util.Map.of(org.bukkit.Material.SAND, 4, org.bukkit.Material.GRAVEL, 4), "water", 1000, 8), drum.mix());
        assertEquals(16, drum.convert().size());
        assertEquals(org.bukkit.Material.CYAN_CONCRETE, drum.convert().get(org.bukkit.Material.CYAN_DYE));
        Path v = Files.createDirectories(dir.resolve("vehicles")), m = Files.createDirectories(dir.resolve("modules"));
        String hose = "slot: tool\ntier: 1\nwork: {type: head, pour: true, only: [\"%s\"]}\nparts: []\n";
        Files.writeString(m.resolve("good.yml"), hose.formatted("*_CONCRETE"));
        Files.writeString(m.resolve("bad.yml"), hose.formatted("*_CONCRET"));
        Files.writeString(m.resolve("dry.yml"), "slot: front\ntier: 1\nwork: {type: mix, convert: {RED_DYE: RED_CONCRETE}}\nparts: []\n");
        Catalog mine = Catalog.load(v, m);
        assertEquals(java.util.Set.of("good"), mine.modules().keySet(), mine.problems().toString());
        assertEquals(2, mine.problems().size());
        assertTrue(mine.modules().get("good").work().only().has(org.bukkit.Material.LIME_CONCRETE));
        assertFalse(mine.modules().get("good").work().only().has(org.bukkit.Material.LIME_CONCRETE_POWDER));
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
