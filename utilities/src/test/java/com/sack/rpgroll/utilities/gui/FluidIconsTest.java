package com.sack.rpgroll.utilities.gui;

import org.bukkit.event.inventory.ClickType;
import com.sack.rpgroll.utilities.api.FluidRole;
import com.sack.rpgroll.utilities.api.TankSpec;
import com.sack.rpgroll.utilities.fluid.FluidTanks;
import com.sack.rpgroll.utilities.recipe.UtilRecipe;
import com.sack.rpgroll.utilities.recipe.UtilRecipe.Part;
import org.bukkit.Color;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.components.CustomModelDataComponent;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class FluidIconsTest extends MachineMenuFixture {
    private final FluidTanks tanks = new FluidTanks(List.of(new TankSpec(FluidRole.BUFFER, 8_000)), (t, f) -> true);

    @Test void nameShowsAmountAndCapacity() {
        tanks.fill("water", 4_000, false);
        assertEquals("menu.fluid.tank fluid Agua amount 4,000 capacity 8,000", names.get(fluidIcons.tank(tanks, 0, "menu.fluid.hint")));
        FluidIcons english = new FluidIcons(lang, () -> fluids, () -> items, stacks, () -> "en", new Emptying(() -> 0, (who, d, what) -> { }), (p, d) -> { });
        assertEquals("menu.fluid.tank fluid Water amount 4,000 capacity 8,000", names.get(english.tank(tanks, 0, "menu.fluid.hint")));
    }

    @Test void unknownFluidShowsQuestionMark() {
        tanks.fill("mercury", 500, false); // se borró de fluids.yml
        ItemStack icon = fluidIcons.tank(tanks, 0, "menu.fluid.hint");
        assertEquals("menu.fluid.tank fluid menu.fluid.unknown amount 500 capacity 8,000", names.get(icon));
        assertModel(icon, "fluid", Color.GRAY);
    }

    @Test void emptyTank() {
        ItemStack icon = fluidIcons.tank(tanks, 0, "menu.fluid.hint");
        assertEquals("menu.fluid.tank fluid menu.fluid.empty amount 0 capacity 8,000", names.get(icon));
        assertEquals(List.of("menu.fluid.hint"), lores.get(icon));
        assertModel(icon, "fluid_empty", null);
    }

    @Test void iconHasTheColourOfItsFluid() {
        tanks.fill("water", 1, false);
        assertModel(fluidIcons.tank(tanks, 0, "menu.fluid.hint"), "fluid", Color.fromRGB(0x3F76E4));
    }

    @SuppressWarnings("unchecked")
    private static void assertModel(ItemStack icon, String model, Color color) {
        ArgumentCaptor<Consumer<ItemMeta>> edit = ArgumentCaptor.forClass(Consumer.class);
        verify(icon).editMeta(edit.capture());
        ItemMeta meta = mock(ItemMeta.class);
        CustomModelDataComponent data = mock(CustomModelDataComponent.class);
        when(meta.getCustomModelDataComponent()).thenReturn(data);
        edit.getValue().accept(meta);
        verify(meta).setItemModel(new NamespacedKey("rpgroll_utilities", model));
        if (color == null) {
            verify(meta, never()).setCustomModelDataComponent(any());
        } else {
            verify(data).setColors(List.of(color));
            verify(meta).setCustomModelDataComponent(data);
        }
    }

    /** El ítem que enseña el recetario: siempre igual para un fluido, así se puede seguir de una receta a otra. */
    @Test void itemHasOnlyTheName() {
        ItemStack icon = fluidIcons.item("water");
        assertEquals("recipe_viewer.fluid fluid Agua", names.get(icon));
        assertNull(lores.get(icon));
        assertModel(icon, "fluid", Color.fromRGB(0x3F76E4));
    }

    @Test void fluidAndChanceNotes() {
        UtilRecipe r = new UtilRecipe("w/a", "w", 3, 0, List.of(new Part("RAW_IRON", 1)), new Part("dust_iron", 2), 1, 20,
                Map.of("water", 1000L), Map.of("steam", 50L), Map.of("lava", 2000L, "water", 1L),
                List.of(new UtilRecipe.Extra("dust_iron", 1, 0.5), new UtilRecipe.Extra("GOLD_NUGGET", 2, 0.125)));
        assertEquals(List.of("recipe_viewer.fluid_in fluid Agua amount 1,000",
                "recipe_viewer.catalyst fluid Lava amount 2,000", "recipe_viewer.catalyst fluid Agua amount 1", // por id
                "recipe_viewer.fluid_out fluid Vapor amount 50",
                "recipe_viewer.extra item item.PAPER#dust_iron amount 1 chance 50",
                "recipe_viewer.extra item item.GOLD_NUGGET amount 2 chance 12.5"),
                fluidIcons.notes(r).stream().map(MachineMenuFixture::plain).toList());
        assertEquals(List.of(), fluidIcons.notes(recipes.byId("crusher/iron").orElseThrow()));
    }

    /** Un clic con experiencia: izquierdo mete, derecho saca, con Mayús todo. Con algo en el cursor, nada. */
    @Test void experienceGoesInAndOutWithClicks() {
        put(new XpMachine());
        int[] total = {165};
        when(player.calculateTotalExperiencePoints()).thenAnswer(i -> total[0]);
        when(player.getLevel()).thenAnswer(i -> total[0] >= 160 ? 10 : 0);
        doAnswer(i -> total[0] = i.getArgument(0)).when(player).setExperienceLevelAndProgress(org.mockito.ArgumentMatchers.anyInt());
        MachineMenu menu = machineMenu();
        assertEquals(List.of("menu.fluid.xp_hint"), lores.get(top[28]));
        click(menu, 28, ClickType.LEFT, stacks.of("BUCKET", 1));
        click(menu, 28, ClickType.DOUBLE_CLICK, stacks.air());
        assertEquals(165, total[0]);
        click(menu, 28, ClickType.LEFT, stacks.air());
        assertEquals(160, total[0]);
        assertEquals(100, device.fluids.amount(0));
        assertTrue(device.dirty);
        click(menu, 28, ClickType.SHIFT_LEFT, stacks.air());
        assertEquals(0, total[0]);
        assertEquals(3_300, device.fluids.amount(0));
        click(menu, 28, ClickType.RIGHT, stacks.air());
        assertEquals(7, total[0]);
        click(menu, 28, ClickType.SHIFT_RIGHT, stacks.air());
        assertEquals(165, total[0]);
        assertEquals(0, device.fluids.amount(0));
    }

    private static final class XpMachine implements com.sack.rpgroll.utilities.machine.WorkMachine {
        @Override public String id() { return "xp"; }
        @Override public int tier() { return 3; }
        @Override public int inputSlots() { return 2; }
        @Override public int outputSlots() { return 1; }
        @Override public String menu() { return "machine_generic_fluid"; }
        @Override public boolean experience() { return true; }
        @Override public List<TankSpec> tanks() { return List.of(new TankSpec(FluidRole.INPUT, 64_000)); }
        @Override public boolean acceptsFluid(com.sack.rpgroll.utilities.api.DeviceView d, int t, String f) { return f.equals("experience"); }
    }
}
