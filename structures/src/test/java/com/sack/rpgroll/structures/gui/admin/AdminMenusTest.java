package com.sack.rpgroll.structures.gui.admin;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.structures.StructuresPlugin;
import com.sack.rpgroll.structures.catalog.Problem;
import com.sack.rpgroll.structures.catalog.StructureLoader;
import com.sack.rpgroll.structures.config.WorkbenchSettings.Size;
import com.sack.rpgroll.structures.workbench.WorkbenchTier;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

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

    @TempDir File data;

    @Test void flushTellsTheAdminWhenTheEditedStructureNoLongerLoads() throws Exception {
        StructuresPlugin plugin = mock(StructuresPlugin.class);
        LangManager lang = mock(LangManager.class);
        Player p = mock(Player.class);
        when(plugin.lang()).thenReturn(lang);
        when(p.getUniqueId()).thenReturn(UUID.randomUUID());
        File yml = new File(data, "choza.yml");
        Files.writeString(yml.toPath(), "tier: 1\n");
        when(plugin.loadCatalog()).thenReturn(new StructureLoader.LoadResult(List.of(), List.of(
                new Problem("choza.yml", "schematic", "más grande que el nivel 1"), new Problem("otra.yml", "k", "r"))));

        AdminEditMenu.save(plugin, p, yml, "tier", 1);
        AdminEditMenu.flush(plugin, p);

        verify(lang).send(p, "admin.edit.unloaded", "id", "choza", "problems", 1);
        verify(lang).send(p, "admin.validate.problem", "file", "choza.yml", "key", "schematic", "reason",
                "más grande que el nivel 1");
        verify(lang, never()).send(p, "admin.validate.problem", "file", "otra.yml", "key", "k", "reason", "r");
        AdminEditMenu.flush(plugin, p); // sin cambios pendientes, ni recarga ni aviso
        verify(plugin, times(1)).loadCatalog();
    }

    @Test void tierOnlyAcceptsALevelWhoseBoxHoldsTheSchematic() {
        Map<WorkbenchTier, Size> max = Map.of(WorkbenchTier.CONSTRUCTOR, new Size(9, 9, 9),
                WorkbenchTier.INGENIERO, new Size(16, 24, 16), WorkbenchTier.ARQUITECTO, new Size(32, 48, 32));
        Size box = new Size(12, 5, 4);
        assertFalse(AdminEditMenu.fitsTier(box, 1, max));
        assertTrue(AdminEditMenu.fitsTier(box, 2, max));
        assertTrue(AdminEditMenu.fitsTier(box, 3, max));
        assertTrue(AdminEditMenu.fitsTier(new Size(4, 9, 9), 1, max));
        // Girada 90° también vale, como en el cargador.
        Map<WorkbenchTier, Size> flat = Map.of(WorkbenchTier.CONSTRUCTOR, new Size(4, 9, 12));
        assertTrue(AdminEditMenu.fitsTier(box, 1, flat));
        assertFalse(AdminEditMenu.fitsTier(box, 2, flat), "un nivel sin caja no admite nada");
        assertFalse(AdminEditMenu.fitsTier(box, 7, max));
    }

    @Test void modeOnlyTogglesOnPlainClicks() {
        // «Modo» cambia solo si step != 0: doble clic, Q y teclas numéricas no lo tocan.
        for (ClickType c : List.of(ClickType.DOUBLE_CLICK, ClickType.DROP, ClickType.CONTROL_DROP,
                ClickType.NUMBER_KEY, ClickType.MIDDLE, ClickType.SWAP_OFFHAND)) {
            assertEquals(0, AdminEditMenu.step(c, 1), c.name());
        }
    }
}
