package com.sack.rpgroll.structures.gui.admin;

import org.bukkit.event.inventory.ClickType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Lógica pura de los menús del editor: ciclos, pasos de los clics y cambios en la lista de materiales. */
class AdminMenusTest {

    @Test void cycleWrapsBothWaysAndStartsAtAnEndWhenUnknown() {
        List<String> orders = List.of("bottom_up", "layers", "center_out");
        assertEquals("layers", AdminEditMenu.cycle(orders, "bottom_up", 1));
        assertEquals("bottom_up", AdminEditMenu.cycle(orders, "center_out", 1));
        assertEquals("center_out", AdminEditMenu.cycle(orders, "bottom_up", -1));
        assertEquals("bottom_up", AdminEditMenu.cycle(orders, "stages", 1));
        assertEquals("center_out", AdminEditMenu.cycle(orders, "stages", -1));
        assertEquals(1, AdminEditMenu.cycle(List.of(1, 2, 3), 3, 1));
    }

    @Test void clicksMapToStepsAndLanguages() {
        assertEquals(1, AdminEditMenu.step(ClickType.LEFT, 16));
        assertEquals(-1, AdminEditMenu.step(ClickType.RIGHT, 16));
        assertEquals(16, AdminEditMenu.step(ClickType.SHIFT_LEFT, 16));
        assertEquals(-10, AdminEditMenu.step(ClickType.SHIFT_RIGHT, 10));
        assertEquals(0, AdminEditMenu.step(ClickType.MIDDLE, 10));
        assertEquals("es", AdminEditMenu.nameLang(ClickType.LEFT));
        assertEquals("en", AdminEditMenu.nameLang(ClickType.RIGHT));
        assertEquals("pt", AdminEditMenu.nameLang(ClickType.SHIFT_LEFT));
        assertNull(AdminEditMenu.nameLang(ClickType.DROP));
    }

    /** El ciclo de «Módulo» nunca da «ninguno»: quitarlo es aparte (Q), y solo tras el menú de confirmar. */
    @Test void moduleCycleNeverRemovesTheModule() {
        for (String from : List.of("", "farm", "mob_farm", "parcel", "otro")) {
            assertNotEquals("", AdminEditMenu.cycle(AdminEditMenu.MODULES, from, 1), from);
            assertNotEquals("", AdminEditMenu.cycle(AdminEditMenu.MODULES, from, -1), from);
        }
        assertEquals(List.of("farm", "mob_farm", "parcel"), AdminEditMenu.MODULES);
        assertTrue(AdminEditMenu.removesModule(ClickType.DROP));
        assertTrue(AdminEditMenu.removesModule(ClickType.CONTROL_DROP));
        assertFalse(AdminEditMenu.removesModule(ClickType.LEFT));
        assertFalse(AdminEditMenu.removesModule(ClickType.RIGHT));
    }

    @Test void moneyAcceptsCommaAndRefusesNegativeOrJunk() {
        assertEquals(12.5, AdminEditMenu.money(" 12,5 "));
        assertEquals(0.0, AdminEditMenu.money("0"));
        assertNull(AdminEditMenu.money("-1"));
        assertNull(AdminEditMenu.money("NaN"));
        assertNull(AdminEditMenu.money("mucho"));
    }

    static List<Map<?, ?>> raw() {
        Map<String, Object> planks = new LinkedHashMap<>();
        planks.put("item", "minecraft:oak_planks");
        planks.put("amount", 40);
        Map<String, Object> wood = new LinkedHashMap<>();
        wood.put("any_of", List.of("minecraft:oak_log", "minecraft:spruce_log"));
        wood.put("amount", 2);
        wood.put("optional", true);
        return new ArrayList<>(List.of(planks, wood));
    }

    @Test void materialsAdjustNeverBelowOneAndKeepOtherKeys() {
        List<Map<String, Object>> m = AdminMaterialsMenu.copy(raw());
        AdminMaterialsMenu.adjust(m, 0, 16);
        AdminMaterialsMenu.adjust(m, 1, -16);
        assertEquals(56, m.get(0).get("amount"));
        assertEquals(1, m.get(1).get("amount"));
        assertEquals(true, m.get(1).get("optional"));
        assertEquals(List.of("minecraft:oak_log", "minecraft:spruce_log"), m.get(1).get("any_of"));
        assertEquals(40, raw().getFirst().get("amount"), "la copia no toca el original");
    }

    @Test void addingFromTheHandSumsOneOrAppends() {
        List<Map<String, Object>> m = AdminMaterialsMenu.copy(raw());
        AdminMaterialsMenu.addOne(m, "minecraft:oak_planks");
        AdminMaterialsMenu.addOne(m, "minecraft:glass");
        assertEquals(41, m.get(0).get("amount"));
        assertEquals(Map.of("item", "minecraft:glass", "amount", 1), m.get(2));
        assertEquals(3, m.size());
        m.remove(1);
        assertEquals(List.of("minecraft:oak_planks", "minecraft:glass"), m.stream().map(x -> x.get("item")).toList());
    }
}
