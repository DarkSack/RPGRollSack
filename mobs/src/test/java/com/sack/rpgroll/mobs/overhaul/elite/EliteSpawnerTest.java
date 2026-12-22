package com.sack.rpgroll.mobs.overhaul.elite;

import com.sack.rpgroll.mobs.overhaul.FakeMob;
import com.sack.rpgroll.mobs.overhaul.variant.VariantGroup;
import com.sack.rpgroll.mobs.rarity.MobRarities;

import net.kyori.adventure.text.Component;

import org.bukkit.Location;
import org.bukkit.entity.Zombie;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class EliteSpawnerTest {

    private final EliteWorld w = new EliteWorld("{id: a}", "{id: b}", "{id: c}");
    private final MobRarities rarities = mock(MobRarities.class);
    private double roll = 0.1;
    private boolean modeled;
    private final EliteSpawner spawner = new EliteSpawner(() -> w.enabled, () -> EliteRulesTest.rules("""
            tiers:
              raro: {chance: 25, count: 1}
              galactico: {chance: 100, count: 2-3}
            """), rarities, w.elites, w.applier, w.caps, mob -> modeled, () -> roll);

    @AfterEach
    void tearDown() {
        w.close();
    }

    /** @return cuántos modificadores le tocaron */
    private int spawn(String rarity) {
        FakeMob<Zombie> zombie = w.zombie(20);
        if (rarity != null) {
            when(rarities.tierOf(zombie.entity)).thenReturn(new MobRarities.Tier(rarity, Component.text(rarity), 1, 1,
                    1, 1, 1, 0, 1, false, false, false));
        }
        CreatureSpawnEvent event = mock(CreatureSpawnEvent.class);
        when(event.getEntity()).thenReturn(zombie.entity);
        when(event.getLocation()).thenReturn(new Location(w.world, 0, 64, 0));
        spawner.onSpawn(event);
        return w.applier.ids(zombie.entity).size();
    }

    @Test
    void aRareOneOnlySometimes() {
        assertEquals(1, spawn("raro"));
        roll = 0.24;
        assertEquals(1, spawn("raro"));
        roll = 0.26;
        assertEquals(0, spawn("raro"));
    }

    @Test
    void aGalacticGetsTwoOrThree() {
        assertEquals(2, spawn("galactico"));
        roll = 0.99;
        assertEquals(3, spawn("galactico"));
    }

    @Test
    void noRarityNoElite() {
        assertEquals(0, spawn(null));
        assertEquals(0, spawn("legendario"));
        w.enabled = false;
        assertEquals(0, spawn("galactico"));
    }

    @Test
    void aVariantCanBeElite() {
        modeled = true;
        assertEquals(2, spawn("galactico"));
    }

    @Test
    void modelledOnesSkipGiantAndSpectral() {
        w.files.put("a", EliteWorld.elite("{id: a, no-model: true}"));
        w.files.put("b", EliteWorld.elite("{id: b, no-model: true}"));
        assertEquals(2, spawn("galactico"));
        modeled = true;
        assertEquals(1, spawn("galactico"));
    }

    @Test
    void aFullChunkKeepsTheRarity() {
        for (int i = 0; i < 2; i++) {
            w.caps.add(UUID.randomUUID(), VariantGroup.ELITE, 4L << 32, "w", "elite", null);
        }
        assertEquals(2, spawn("galactico"));
        w.caps.add(UUID.randomUUID(), VariantGroup.ELITE, 0, "w", "elite", null);
        w.caps.add(UUID.randomUUID(), VariantGroup.ELITE, 0, "w", "elite", null);
        assertEquals(0, spawn("galactico"));
    }

    @Test
    void theBundledRulesNameRealRarities() {
        var rules = EliteRules.from(org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(
                new java.io.File("src/main/resources/elites/_rules.yml")));
        assertEquals(java.util.Set.of("raro", "legendario", "galactico"), rules.tiers().keySet());
        assertEquals(EliteRules.Limits.DEFAULTS, rules.limits());
        assertEquals(5, rules.forbidden().size());
        assertEquals(List.of(25.0, 100.0), List.of(rules.tiers().get("raro").chance(),
                rules.tiers().get("legendario").chance()));
    }

}
