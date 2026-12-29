package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.fluid.TankType;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.gui.listener.GUIListener;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.api.FluidRole;
import com.sack.rpgroll.utilities.api.TankSpec;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.energy.generator.CombustionGenerator;
import com.sack.rpgroll.utilities.energy.generator.LavaGenerator;
import com.sack.rpgroll.utilities.fluid.OneTankType;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/** El menú de los bloques con un solo depósito, y el icono del depósito en el del generador de lava. */
class FluidDeviceMenuTest extends MachineMenuFixture {
    private static final int FIXED = 4;
    private static final int BUCKET_IN = 11;
    private static final int TANK = 13;
    private static final int BUCKET_OUT = 15;

    /** Un tanque de 8 000 mB que admite todo. */
    private OneTankType tankType() {
        return new OneTankType(new TankSpec(FluidRole.BUFFER, 8_000), () -> fluids, () -> items) {
            @Override public String id() { return "tank"; }
            @Override public int tier() { return 1; }
            @Override public String menu() { return "tank_generic"; }
        };
    }

    private FluidDeviceMenu menu() {
        FluidDeviceMenu m = new FluidDeviceMenu(player, device, lang, index, trust, Runnable::run, (p, d) -> allowed,
                id -> stacks.of("PAPER#" + id, 1), fluidIcons);
        m.open();
        return m;
    }

    @Test void showsTankBucketsAndBottomRow() {
        put(tankType());
        device.fluids.fill("water", 2_500, false);
        fill(OneTankType.BUCKET_OUT, "BUCKET", 2);
        menu();
        assertEquals("menu.fluid.tank fluid Agua amount 2,500 capacity 8,000", names.get(top[TANK]));
        assertEquals(2, top[BUCKET_OUT].getAmount());
        assertEquals("menu.device.state state state.NO_INPUT", names.get(top[18]));
        assertEquals("menu.device.owner owner Sack", names.get(top[20]));
        assertEquals("menu.device.info", names.get(top[22]));
        assertEquals("menu.machine.faces", names.get(top[24]));
        assertEquals(Material.LEVER, buttons.get(top[26]));
    }

    /** Un tanque de verdad: el único que se puede fijar. */
    private void putTank() {
        put(new TankType(TestBlocks.def("tank", "{type: tank, tier: 1, capacity: 8000}"), () -> new BlockLook("a:off", "a:on", "tank_generic"),
                () -> fluids, () -> items, d -> { }));
    }

    @Test void onlyATankShowsWhatItIsFixedTo() {
        put(tankType());
        menu();
        assertNotEquals("menu.fluid.fixed fluid menu.fluid.any", names.get(top[FIXED]));
        putTank();
        menu();
        assertEquals("menu.fluid.fixed fluid menu.fluid.any", names.get(top[FIXED]));
    }

    @Test void clicksGoThroughTheLiquids() {
        putTank();
        List<String> order = new java.util.ArrayList<>(fluids.fluids().keySet());
        FluidDeviceMenu menu = menu();
        device.dirty = false;
        for (String f : order) {
            click(menu, FIXED, ClickType.LEFT, stacks.air());
            assertEquals(f, device.data(TankType.FIXED));
        }
        assertTrue(device.dirty);
        click(menu, FIXED, ClickType.LEFT, stacks.air());
        assertNull(device.data(TankType.FIXED));
        click(menu, FIXED, ClickType.RIGHT, stacks.air());
        assertEquals(order.get(order.size() - 1), device.data(TankType.FIXED));
        allowed = false;
        click(menu, FIXED, ClickType.LEFT, stacks.air());
        assertEquals(order.get(order.size() - 1), device.data(TankType.FIXED));
    }

    @Test void theFirstClickFixesWhatIsInside() {
        for (String f : fluids.fluids().keySet()) {
            putTank();
            device.fluids.fill(f, 10, false);
            click(menu(), FIXED, ClickType.LEFT, stacks.air());
            assertEquals(f, device.data(TankType.FIXED));
        }
    }

    @Test void twoShiftRightClicksThrowTheContentsAway() {
        putTank();
        device.fluids.fill("steam", 750, false);       // no llena un cubo ni lo tiene
        FluidDeviceMenu menu = menu();
        assertEquals(List.of("menu.fluid.hint", "menu.fluid.empty_hint"), lores.get(top[TANK]));
        click(menu, TANK, ClickType.SHIFT_RIGHT, stacks.air());
        assertEquals(750, device.fluids.amount(0));
        verify(lang).send(player, "menu.fluid.empty_ask", "fluid", "Vapor", "amount", "750");
        ticks += 101;                                  // tarde: vuelve a preguntar
        click(menu, TANK, ClickType.SHIFT_RIGHT, stacks.air());
        assertEquals(750, device.fluids.amount(0));
        click(menu, TANK, ClickType.SHIFT_RIGHT, stacks.of("BUCKET", 1)); // con algo en el cursor, nada
        assertEquals(750, device.fluids.amount(0));
        ticks += 100;
        device.dirty = false;
        click(menu, TANK, ClickType.SHIFT_RIGHT, stacks.air());
        assertEquals(0, device.fluids.amount(0));
        assertTrue(device.dirty);
        assertEquals(List.of("steam 750"), emptied);
        device.fluids.fill("steam", 10, false);
        click(menu, TANK, ClickType.SHIFT_RIGHT, stacks.air()); // y otra vez desde el principio
        assertEquals(10, device.fluids.amount(0));
    }

    @Test void theSecondClickCountsOnlyOnTheSameTank() {
        putTank();
        device.fluids.fill("water", 750, false);
        click(menu(), TANK, ClickType.SHIFT_RIGHT, stacks.air());
        Device before = device;
        putTank();
        device.fluids.fill("water", 750, false);
        click(menu(), TANK, ClickType.SHIFT_RIGHT, stacks.air());
        assertEquals(750, before.fluids.amount(0) & device.fluids.amount(0));
        allowed = false;
        click(menu(), TANK, ClickType.SHIFT_RIGHT, stacks.air());
        assertEquals(750, device.fluids.amount(0));
    }

    @Test void ifWhatIsInsideChangesItAsksAgain() {
        putTank();
        device.fluids.fill("water", 750, false);
        FluidDeviceMenu menu = menu();
        click(menu, TANK, ClickType.SHIFT_RIGHT, stacks.air());
        device.fluids.drain(0, 750, false);
        device.fluids.fill("lava", 750, false);
        click(menu, TANK, ClickType.SHIFT_RIGHT, stacks.air());
        assertEquals(750, device.fluids.amount(0));
    }

    @Test void simpleClicksWorkInThePlayersInventory() {
        put(tankType());
        ownInventoryKeepsSimpleClicks(menu());
    }

    @Test void bucketsGoThroughTheirSlots() {
        put(tankType());
        fill(OneTankType.BUCKET_OUT, "BUCKET", 1);
        FluidDeviceMenu menu = menu();
        click(menu, BUCKET_IN, ClickType.LEFT, stacks.of("WATER_BUCKET", 1));
        assertEquals("WATER_BUCKET x1", in(OneTankType.BUCKET_IN));
        click(menu, BUCKET_OUT, ClickType.LEFT, stacks.of("BUCKET", 1));
        assertEquals("BUCKET x1", in(OneTankType.BUCKET_OUT));
        click(menu, BUCKET_OUT, ClickType.LEFT, stacks.air());
        assertEquals("", in(OneTankType.BUCKET_OUT));
        verify(shiftFromPlayer(menu, stacks.of("DIRT", 1)), never()).setCurrentItem(any());
    }

    @Test void emptyBucketOnTheTankTakesFluid() {
        put(tankType());
        device.fluids.fill("water", 1_500, false);
        FluidDeviceMenu menu = menu();
        click(menu, TANK, ClickType.LEFT, stacks.of("BUCKET", 1));
        assertEquals(500, device.fluids.amount(0));
        verify(player).setItemOnCursor(argThat(s -> "WATER_BUCKET".equals(stacks.kind(s))));
        click(menu, TANK, ClickType.LEFT, stacks.of("BUCKET", 1)); // ya no hay un cubo entero
        assertEquals(500, device.fluids.amount(0));
        verify(player, times(1)).setItemOnCursor(any());
    }

    /** Con varios cubos vacíos en el cursor, el lleno va al inventario y, si no cabe, al suelo. */
    @Test void stackOfEmptyBucketsLosesNothing() {
        put(tankType());
        device.fluids.fill("water", 1_000, false);
        FluidDeviceMenu menu = menu();
        PlayerInventory bag = mock(PlayerInventory.class);
        when(player.getInventory()).thenReturn(bag);
        when(bag.addItem(any(ItemStack.class))).thenAnswer(i -> new HashMap<>(java.util.Map.of(0, i.<ItemStack>getArgument(0))));
        click(menu, TANK, ClickType.LEFT, stacks.of("BUCKET", 16));
        verify(player).setItemOnCursor(argThat(s -> "BUCKET".equals(stacks.kind(s)) && s.getAmount() == 15));
        verify(player.getWorld()).dropItemNaturally(any(), argThat(s -> "WATER_BUCKET".equals(stacks.kind(s)) && s.getAmount() == 1));
    }

    @Test void clickFromFarAwayMovesNothing() {
        put(tankType());
        device.fluids.fill("water", 1_000, false);
        FluidDeviceMenu menu = menu();
        location = new Location(null, 1.5, 2.5, 12.0);
        click(menu, TANK, ClickType.LEFT, stacks.of("BUCKET", 1));
        shiftFromPlayer(menu, stacks.of("WATER_BUCKET", 1));
        assertEquals(1_000, device.fluids.amount(0));
        assertEquals("", in(OneTankType.BUCKET_IN));
        verify(player, times(2)).closeInventory();
    }

    @Test void facesOpenFromTheMenuAndRefreshRepaints() {
        put(tankType());
        FluidDeviceMenu menu = menu();
        device.fluids.fill("lava", 1_000, false);
        menu.refreshEnergy();
        assertEquals("menu.fluid.tank fluid Lava amount 1,000 capacity 8,000", names.get(top[TANK]));
        click(menu, 24, ClickType.LEFT, stacks.air());
        assertInstanceOf(FacesMenu.class, GUIListener.getActiveGUI(player));
    }

    @Test void combustionGeneratorUsesTheCommonBackground() {
        CombustionGenerator type = new CombustionGenerator(TestBlocks.def("gen_combustion",
                "{type: generator_combustion, tier: 2, re-per-tick: 100, mb-per-tick: 1}"), EnergyConfig.DEFAULTS,
                () -> BlockLook.generic("generator_combustion", 2, false), () -> fluids, () -> items);
        assertEquals("fluid_device", type.menu());
        put(type);
        EnergySpec.setStored(device, 1_234);
        menu();
        assertTrue(lores.get(top[22]).contains("menu.device.energy stored 1,234 capacity 100,000"));
    }

    @Test void deviceMenuTitleUsesTheShortKey() {
        put(new LavaGenerator(TestBlocks.def("gen_lava", "{type: generator_lava, tier: 1, re-per-tick: 40, re-per-bucket: 20000}"),
                EnergyConfig.DEFAULTS, () -> BlockLook.of("gen_lava")));
        new DeviceMenu(player, device, lang, index, trust, Runnable::run, (p, d) -> allowed, fluidIcons).open();
        verify(lang).component(eq("menu.device.header"), eq("type"), any());
        verify(lang, never()).component(eq("menu.device.title"), any(), any());
    }

    @Test void lavaGeneratorShowsItsTank() {
        LavaGenerator type = new LavaGenerator(TestBlocks.def("gen_lava", "{type: generator_lava, tier: 1, re-per-tick: 40, re-per-bucket: 20000}"),
                EnergyConfig.DEFAULTS, () -> BlockLook.of("gen_lava"));
        put(type);
        DeviceMenu menu = new DeviceMenu(player, device, lang, index, trust, Runnable::run, (p, d) -> allowed, fluidIcons);
        menu.open();
        int tank = type.inventorySize() + 6;
        assertEquals("menu.fluid.tank fluid menu.fluid.empty amount 0 capacity 4,000", names.get(top[tank]));
        click(menu, tank, ClickType.LEFT, stacks.of("LAVA_BUCKET", 1));
        assertEquals(1_000, device.fluids.amount(0));
        verify(player).setItemOnCursor(argThat(s -> "BUCKET".equals(stacks.kind(s))));
        device.fluids.fill("lava", 500, false);
        menu.refreshEnergy();
        assertEquals("menu.fluid.tank fluid Lava amount 1,500 capacity 4,000", names.get(top[tank]));
        assertEquals(List.of("menu.fluid.hint", "menu.fluid.empty_hint"), lores.get(top[tank]));
    }

    /** Vacío también enseña que se llena con un clic, y no tiene cubos ni líquido que elegir. */
    @Test void theExperienceTankIsFilledByHand() {
        put(new TankType(TestBlocks.def("tank_xp", "{type: tank, tier: 2, capacity: 64000, fluid: experience}"), () -> new BlockLook("a:off", "a:on", "tank_xp"),
                () -> fluids, () -> items, d -> { }));
        FluidDeviceMenu menu = menu();
        assertEquals(List.of("menu.fluid.xp_hint"), lores.get(top[TANK]));
        assertNotEquals("menu.fluid.fixed fluid menu.fluid.any", names.get(top[FIXED]));
        click(menu, FIXED, ClickType.LEFT, stacks.air());
        assertNull(device.data(TankType.FIXED));
        click(menu, BUCKET_IN, ClickType.LEFT, stacks.of("BUCKET", 1));
        assertTrue(device.inventory.get(0).getAmount() == 0);
    }

    /** Lo que sale del jugador y lo que entra en el tanque van en el mismo guardado: un corte en medio no lo duplica ni lo pierde. */
    @Test void experienceIsSavedWithItsPlayer() {
        var liquids = new com.sack.rpgroll.utilities.fluid.FluidsConfig(java.util.Map.of("experience",
                new com.sack.rpgroll.utilities.fluid.FluidDef("experience", java.util.Map.of(), 0, null, null)), List.of());
        put(new TankType(TestBlocks.def("tank_xp", "{type: tank, tier: 2, capacity: 64000, fluid: experience}"), () -> new BlockLook("a:off", "a:on", "tank_xp"),
                () -> liquids, () -> items, d -> { }));
        org.mockito.Mockito.when(player.getLevel()).thenReturn(3);
        org.mockito.Mockito.when(player.calculateTotalExperiencePoints()).thenReturn(27);
        click(menu(), TANK, ClickType.SHIFT_LEFT, stacks.air());
        assertEquals(27 * 20, device.fluids.amount(0));
        assertEquals(List.of(device), learned);
    }
}
