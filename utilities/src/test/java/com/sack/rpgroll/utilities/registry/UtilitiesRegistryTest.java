package com.sack.rpgroll.utilities.registry;

import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.api.EnergySpec;
import org.bukkit.Material;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class UtilitiesRegistryTest {
    private final UtilitiesRegistry registry = new UtilitiesRegistry(m -> m == CHEST);
    // Material no se puede consultar sin servidor (Registry): se simulan sus propiedades.
    private static final Material STONE = material(true, false), CHEST = material(true, false),
            SAND = material(true, true), TORCH = material(false, false);
    private final Plugin a = mock(Plugin.class);
    private final Plugin b = mock(Plugin.class);

    private static Material material(boolean solid, boolean gravity) {
        Material m = mock(Material.class);
        when(m.isBlock()).thenReturn(true);
        when(m.isSolid()).thenReturn(solid);
        when(m.hasGravity()).thenReturn(gravity);
        return m;
    }

    private static DeviceType type(String id, Material carrier) {
        return new DeviceType() {
            public String id() { return id; }
            public int tier() { return 1; }
            public Material carrier() { return carrier; }
        };
    }

    @Test void duplicateIdIsRejectedAcrossPlugins() {
        registry.register(a, type("crusher", STONE));
        assertThrows(IllegalArgumentException.class, () -> registry.register(b, type("crusher", STONE)));
    }

    @Test void reservedMaterialIdsAreRejected() {
        registry.reserve(java.util.List.of("gear", "compressed_dirt_x1"));
        var ex = assertThrows(IllegalArgumentException.class, () -> registry.register(a, type("gear", STONE)));
        assertTrue(ex.getMessage().contains("reservado"));
        assertThrows(IllegalArgumentException.class, () -> registry.register(b, type("compressed_dirt_x1", STONE)));
        registry.register(a, type("crusher", STONE));
        assertTrue(registry.get("crusher").isPresent());
    }

    @Test void badIdIsRejected() {
        for (String id : new String[]{"Crusher", "a b", "x:y", ""}) {
            assertThrows(IllegalArgumentException.class, () -> registry.register(a, type(id, STONE)), id);
        }
    }

    @Test void containerCarrierIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> registry.register(a, type("box", CHEST)));
    }

    @Test void gravityCarrierIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> registry.register(a, type("dune", SAND)));
    }

    @Test void nonSolidCarrierIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> registry.register(a, type("torch", TORCH)));
    }

    @Test void unregisterAllRemovesOnlyThatPluginsTypes() {
        registry.register(a, type("one", STONE));
        registry.register(b, type("two", STONE));
        registry.unregisterAll(a);
        assertEquals(Optional.empty(), registry.get("one"));
        assertTrue(registry.get("two").isPresent());
    }

    private static DeviceType sized(String id, int size) {
        return new DeviceType() {
            public String id() { return id; }
            public int tier() { return 1; }
            public Material carrier() { return STONE; }
            public int inventorySize() { return size; }
        };
    }

    @Test void inventorySizeMustBeWholeRowsUpTo54() {
        for (int bad : new int[]{-9, 10, 63}) {
            assertThrows(IllegalArgumentException.class, () -> registry.register(a, sized("bad" + (bad + 100), bad)));
        }
        registry.register(a, sized("none", 0));
        registry.register(a, sized("double_chest", 54));
        assertTrue(registry.get("double_chest").isPresent());
    }

    private static DeviceType plain(String id, int size, EnergySpec energy) {
        return new DeviceType() {
            public String id() { return id; }
            public int tier() { return 1; }
            public Material carrier() { return STONE; }
            public int inventorySize() { return size; }
            public EnergySpec energy() { return energy; }
            public boolean plainDrop() { return true; }
        };
    }

    @Test void registryRejectsPlainDropWithInventory() {
        assertThrows(IllegalArgumentException.class, () -> registry.register(a, plain("pd_inv", 9, null)));
    }

    @Test void registryRejectsPlainDropWithNonCableEnergy() {
        EnergySpec gen = new EnergySpec(10, 0, 1, EnergyRole.PRODUCER, 0);
        assertThrows(IllegalArgumentException.class, () -> registry.register(a, plain("pd_gen", 0, gen)));
    }

    @Test void registryAcceptsPlainDropForCableOrNoEnergy() {
        registry.register(a, plain("pd_none", 0, null));
        registry.register(a, plain("pd_cable", 0, new EnergySpec(0, 100, 100, EnergyRole.CABLE, 0)));
        assertTrue(registry.get("pd_cable").isPresent());
    }
}
