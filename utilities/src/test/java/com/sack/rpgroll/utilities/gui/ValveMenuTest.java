package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.pipe.ConduitType;
import com.sack.rpgroll.utilities.pipe.ValveType;
import com.sack.rpgroll.utilities.pipe.Valves;
import com.sack.rpgroll.utilities.world.FakeWorld;
import com.sack.rpgroll.utilities.world.Redstone;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.inventory.ClickType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ValveMenuTest extends MachineMenuFixture {
    private static final int REDSTONE = 10;
    private static final int OPEN = 13;
    private static final int FLUID = 15;
    private static final int LIMIT = 16;
    private final Valves valves = new Valves(new FakeWorld(), () -> 0);

    @BeforeEach void valve() {
        put(new ValveType(TestBlocks.def("valve", "{type: valve, tier: 2}"), () -> BlockLook.of("valve"), valves));
        org.mockito.Mockito.when(trust.trusted(org.mockito.ArgumentMatchers.any())).thenReturn(new java.util.concurrent.CompletableFuture<>());
    }

    private ValveMenu menu() {
        ValveMenu m = new ValveMenu(player, device, lang, index, trust, Runnable::run, (p, d) -> allowed, fluidIcons, valves);
        m.open();
        return m;
    }

    private void left(ValveMenu m, int slot) { click(m, slot, ClickType.LEFT, stacks.air()); }

    private void right(ValveMenu m, int slot) { click(m, slot, ClickType.RIGHT, stacks.air()); }

    @Test void theBigButtonOpensAndCloses() {
        ValveMenu m = menu();
        assertEquals("menu.valve.open", names.get(top[OPEN]));
        assertEquals("menu.valve.why.open", names.get(top[18]));
        left(m, OPEN);
        assertTrue(ValveType.closed(device));
        assertEquals("menu.valve.closed", names.get(top[OPEN]));
        assertEquals("menu.valve.why.closed", names.get(top[18]));
        right(m, OPEN);
        assertFalse(ValveType.closed(device));
    }

    @Test void eachButtonGoesBothWays() {
        ValveMenu m = menu();
        left(m, REDSTONE);
        assertEquals(Redstone.POWERED, Redstone.of(device));
        List<String> liquids = new ArrayList<>(fluids.fluids().keySet());
        left(m, FLUID);
        assertEquals(liquids.get(0), device.data(ValveType.FLUID));
        right(m, FLUID);
        assertNull(device.data(ValveType.FLUID));
        right(m, FLUID);
        assertEquals(liquids.get(liquids.size() - 1), device.data(ValveType.FLUID));
        for (long n : new long[]{100, 250, 500, 1_000, 4_000, 0}) {
            left(m, LIMIT);
            assertEquals(n, ValveType.limit(device));
        }
        right(m, LIMIT);
        assertEquals(4_000, ValveType.limit(device));
        assertEquals("menu.valve.limit number 4,000", names.get(top[LIMIT]));
        assertTrue(device.dirty);
    }

    @Test void withoutAccessNothingChanges() {
        ValveMenu m = menu();
        allowed = false;
        for (int slot : new int[]{REDSTONE, OPEN, FLUID, LIMIT}) left(m, slot);
        assertTrue(device.data.isEmpty());
    }

    @Test void itWarnsOnlyBetweenTwoUniversals() {
        menu();
        assertFalse(lores.get(top[OPEN]).contains("menu.valve.cuts"));
        universal(0);
        menu();
        assertFalse(lores.get(top[OPEN]).contains("menu.valve.cuts"));
        universal(1);
        menu();
        assertTrue(lores.get(top[OPEN]).contains("menu.valve.cuts"));
    }

    private void universal(int face) {
        ConduitType t = new ConduitType(TestBlocks.def("u", "{type: conduit, tier: 3, carries: [item, fluid, experience, energy]}"),
                EnergyConfig.DEFAULTS, () -> BlockLook.of("u"));
        index.put(new Device(UUID.randomUUID(), t, device.pos.neighbours().get(face), device.owner, "PRIVATE", device.state,
                new HashMap<>(), new DeviceInventory(0, stacks)));
    }

    @Test void everyTextExists() {
        for (String l : List.of("es", "en", "pt_BR")) {
            YamlConfiguration y = YamlConfiguration.loadConfiguration(new File("src/main/resources/lang/" + l + ".yml"));
            for (Valves.Why w : Valves.Why.values()) assertTrue(y.isString("menu.valve.why." + w.id()), l + " " + w);
            for (String k : List.of("open", "closed", "click", "fluid", "fluid_hint", "limit", "no_limit", "limit_hint", "moved", "cuts")) {
                assertTrue(y.isString("menu.valve." + k), l + " " + k);
            }
        }
    }
}
