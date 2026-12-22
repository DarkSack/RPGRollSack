package com.sack.rpgroll.traders.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sack.rpgroll.structures.api.BuiltStructure;
import com.sack.rpgroll.traders.fakes.MutableClock;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Set;
import java.util.UUID;

class StructuresLinkTest {

    static final Set<String> HUT = Set.of("structures:caseta");

    final MutableClock clock = new MutableClock();
    final StructuresLink link = new StructuresLink(clock);
    /** De 100 a 109 en x y z, y de 64 a 70 en y. */
    final BuiltStructure hut = built("world", 100, 100);

    static BuiltStructure built(String world, int x, int z) {
        var box = new com.sack.rpgroll.structures.storage.Box(x, 64, z, x + 9, 70, z + 9);
        return new BuiltStructure(new com.sack.rpgroll.structures.storage.BuildRecord(UUID.randomUUID(), UUID.randomUUID(),
                "Caseta", UUID.randomUUID(), world, x, 64, z, null, box, 0, null), null, null);
    }

    @Test
    void aBuildingAttractsWhoIsNearIt() {
        link.onBuilt(hut);
        assertEquals(HUT, link.near("world", 105, 105, 48));
        assertEquals(HUT, link.near("world", 157, 105, 48)); // a 48 de la pared
        assertEquals(Set.of(), link.near("world", 158, 105, 48));
        assertEquals(Set.of(), link.near("world", 143, 143, 40)); // en diagonal son 48
        assertEquals(Set.of(), link.near("nether", 105, 105, 48));
    }

    @Test
    void theTraderStandsInItOrAtItsDoor() {
        link.onTick(hut);
        assertTrue(link.at("world", 105, 65, 105, HUT));
        assertTrue(link.at("world", 117, 62, 105, HUT)); // 8 bloques fuera, en una cuesta
        assertFalse(link.at("world", 118, 65, 105, HUT));
        assertFalse(link.at("world", 105, 40, 105, HUT)); // la cueva de debajo no es la caseta
        assertFalse(link.at("world", 105, 65, 105, Set.of("structures:torre")));
        assertFalse(link.at("nether", 105, 65, 105, HUT));
    }

    @Test
    void removedOrUnloadedItStopsCounting() {
        link.onBuilt(hut);
        BuiltStructure other = built("world", 300, 300);
        link.onTick(other);
        link.onRemoved(hut);
        assertEquals(Set.of(), link.near("world", 105, 105, 48));
        clock.advance(Duration.ofSeconds(29));
        assertEquals(HUT, link.near("world", 305, 305, 48));
        clock.advance(Duration.ofSeconds(2)); // tres avisos sin llegar: su chunk ya no está cargado
        assertEquals(Set.of(), link.near("world", 305, 305, 48));
        assertFalse(link.at("world", 305, 65, 305, HUT));
        link.onTick(other);
        assertEquals(HUT, link.near("world", 305, 305, 48));
    }

    @Test
    void itsSectionOnlyHasTheType() throws Exception {
        assertEquals("traders", link.type());
        assertEquals(200, link.tickEvery());
        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString("type: traders");
        assertEquals(java.util.List.of(), link.validate(config));
        config.loadFromString("type: traders\nradio: 5");
        assertEquals("radio", link.validate(config).getFirst().key());
    }
}
