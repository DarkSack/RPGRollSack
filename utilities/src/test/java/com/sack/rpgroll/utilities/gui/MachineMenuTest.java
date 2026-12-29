package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.gui.listener.GUIListener;
import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.machine.MachineType;
import com.sack.rpgroll.utilities.machine.Turn;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class MachineMenuTest extends MachineMenuFixture {
    private static final int[] SLOTS = {10, 11, 12, 19, 20, 21, 14, 15, 16, 23, 24, 25, 37, 38, 39, 40};
    private static final int PROGRESS = 22;

    @Test void eachSlotMapsToItsDeviceSlot() {
        device = machine("big", 6, 5, player.getUniqueId());
        location = new Location(null, 5.5, 2.5, 3.5);
        for (int i = 0; i < 16; i++) fill(i, "PAPER#i" + i, i + 1);
        machineMenu();
        for (int i = 0; i < 16; i++) {
            assertEquals("PAPER#i" + i, stacks.kind(top[SLOTS[i]]), "ranura " + i);
            assertEquals(i + 1, top[SLOTS[i]].getAmount());
        }
    }

    @Test void simpleClicksWorkInThePlayersInventory() {
        ownInventoryKeepsSimpleClicks(machineMenu());
    }

    @Test void unusedInputsAreFillerAndDoNothing() {
        MachineMenu menu = machineMenu(); // 3 entradas
        click(menu, 12, ClickType.LEFT, stacks.of("RAW_IRON", 5)); // la tercera sí
        assertEquals("RAW_IRON x5", in(0));
        for (int slot : new int[] {19, 20, 21}) {
            assertNull(top[slot]); // el relleno es aquí null: createFiller está simulado
            click(menu, slot, ClickType.LEFT, stacks.of("RAW_IRON", 5));
            click(menu, slot, ClickType.LEFT, stacks.air());
        }
        assertEquals("RAW_IRON x5", in(0));
    }

    @Test void outputSlotsOnlyGiveItems() {
        fill(MachineType.OUTPUT, "PAPER#dust_iron", 10);
        MachineMenu menu = machineMenu();
        for (ItemStack cursor : List.of(stacks.of("RAW_IRON", 5), stacks.of("PAPER#dust_iron", 5))) {
            click(menu, 14, ClickType.LEFT, cursor);
            click(menu, 15, ClickType.RIGHT, cursor);
        }
        verify(player, never()).setItemOnCursor(any());
        assertEquals("", in(0));
        assertEquals("PAPER#dust_iron x10", in(MachineType.OUTPUT));
        assertFalse(device.dirty);

        click(menu, 14, ClickType.RIGHT, stacks.air());
        verify(player).setItemOnCursor(argThat(s -> s.getAmount() == 5));
        assertEquals("PAPER#dust_iron x5", in(MachineType.OUTPUT));
        assertEquals(5, top[14].getAmount());
        assertTrue(device.dirty);
    }

    @Test void shiftClickFromPlayerGoesToInputsOrUpgrades() {
        MachineMenu menu = machineMenu();
        verify(shiftFromPlayer(menu, stacks.of("RAW_IRON", 64))).setCurrentItem(null);
        verify(shiftFromPlayer(menu, stacks.of(SPEED, 1))).setCurrentItem(null);
        assertEquals("RAW_IRON x64", in(0));
        assertEquals(SPEED + " x1", in(MachineType.UPGRADE));
        assertEquals(64, top[10].getAmount());
        assertEquals(SPEED, stacks.kind(top[37]));
        verify(shiftFromPlayer(menu, stacks.of("DIRT", 1)), never()).setCurrentItem(any());
    }

    @Test void upgradesCanBeTakenBack() {
        fill(MachineType.UPGRADE + 3, SPEED, 1);
        MachineMenu menu = machineMenu();
        click(menu, 40, ClickType.LEFT, stacks.air());
        verify(player).setItemOnCursor(argThat(s -> SPEED.equals(stacks.kind(s))));
        assertEquals("", in(MachineType.UPGRADE + 3));
    }

    private List<Runnable> invalidations() {
        List<Runnable> out = new ArrayList<>();
        out.add(() -> index.remove(device.id));
        out.add(() -> device.busy = true);
        out.add(() -> location = new Location(null, 1.5, 2.5, 12.0));
        return out;
    }

    @Test void clickAfterBreakOrFarAwayMovesNothing() {
        for (Runnable r : invalidations()) {
            location = new Location(null, 1.5, 2.5, 3.5);
            device = machine("crusher", 3, 1, player.getUniqueId());
            fill(0, "RAW_IRON", 5);
            MachineMenu menu = machineMenu();
            clearInvocations(player);
            r.run();
            click(menu, 10, ClickType.LEFT, stacks.air());
            shiftFromPlayer(menu, stacks.of("RAW_IRON", 5));
            assertEquals("RAW_IRON x5", in(0));
            verify(player, times(2)).closeInventory();
            verify(player, never()).setItemOnCursor(any());
        }
    }

    @Test void lostAccessClosesTheMenu() {
        fill(0, "RAW_IRON", 5);
        MachineMenu menu = machineMenu();
        allowed = false;
        click(menu, 10, ClickType.LEFT, stacks.air());
        assertEquals("RAW_IRON x5", in(0));
        verify(player).closeInventory();
        verify(lang).send(player, "menu.device.gone");
    }

    @Test void refreshRepaintsProgress() {
        MachineMenu menu = machineMenu();
        assertEquals("menu.machine.stopped state state.NO_INPUT", names.get(top[PROGRESS]));
        fill(0, "RAW_IRON", 2);
        EnergySpec.setStored(device, 50_000);
        device.type.tick(device, 50);
        menu.refreshEnergy();
        assertEquals("menu.machine.progress percent 50", names.get(top[PROGRESS]));
        assertEquals(List.of("menu.machine.operations count 1", "menu.machine.power energy 20"), lores.get(top[PROGRESS]));
        assertEquals("menu.device.state state state.PROCESSING", names.get(top[45]));
        assertEquals(2, top[10].getAmount());
        assertTrue(lores.get(top[49]).contains("menu.device.energy stored 49,000 capacity 100,000"));

        EnergySpec.setStored(device, 0); // parada a medias: enseña el avance y por qué no sigue
        device.type.tick(device, 10);
        menu.refreshEnergy();
        assertEquals("menu.machine.progress percent 50", names.get(top[PROGRESS]));
        assertEquals("menu.machine.stopped state state.NO_ENERGY", lores.get(top[PROGRESS]).getLast());
    }

    @Test void bottomRowShowsOwnerFacesAndAccess() {
        machineMenu();
        assertEquals("menu.device.owner owner Sack", names.get(top[47]));
        assertEquals("menu.machine.faces", names.get(top[51]));
        assertEquals(Material.LEVER, buttons.get(top[53]));
    }

    @Test void onlyWhoCanChangeAccessSeesItsButton() {
        device = machine("crusher", 3, 1, UUID.randomUUID());
        MachineMenu menu = machineMenu();
        assertNull(top[53]);
        assertEquals("menu.machine.faces", names.get(top[51])); // las caras, cualquiera que pueda usarla
        click(menu, 53, ClickType.LEFT, stacks.air());
        assertSame(menu, GUIListener.getActiveGUI(player));
        click(menu, 51, ClickType.LEFT, stacks.air());
        assertInstanceOf(FacesMenu.class, GUIListener.getActiveGUI(player));
    }

    @Test void numberKeysAndDoubleClicksDoNothing() {
        fill(0, "RAW_IRON", 5);
        MachineMenu menu = machineMenu();
        for (ClickType t : List.of(ClickType.NUMBER_KEY, ClickType.DOUBLE_CLICK, ClickType.DROP, ClickType.SWAP_OFFHAND)) {
            click(menu, 10, t, stacks.air());
            click(menu, 51, t, stacks.air());
        }
        assertEquals("RAW_IRON x5", in(0));
        assertFalse(device.dirty);
        assertSame(menu, GUIListener.getActiveGUI(player));
        assertEquals(DeviceState.NO_INPUT, device.state());
    }

    @Test void menuHidesAndBlocksHiddenSlots() {
        device = machine("small", 3, 2, 1, player.getUniqueId());
        fill(MachineType.OUTPUT + 3, "PAPER#dust_iron", 7); // ranura 9, escondida
        fill(MachineType.OUTPUT, "PAPER#dust_iron", 4);
        MachineMenu menu = machineMenu();
        assertNull(top[SLOTS[MachineType.OUTPUT + 3]]);
        assertEquals(4, top[SLOTS[MachineType.OUTPUT]].getAmount());
        click(menu, SLOTS[MachineType.OUTPUT + 3], ClickType.LEFT, stacks.air());
        click(menu, SLOTS[MachineType.OUTPUT + 3], ClickType.RIGHT, stacks.air());
        verify(player, never()).setItemOnCursor(any());
        assertEquals("PAPER#dust_iron x7", in(MachineType.OUTPUT + 3));
        assertFalse(device.dirty);
    }

    @Test void onlyItsTanksAndBucketSlotsShow() {
        machineMenu(); // una seca
        for (int slot : new int[] {28, 29, 33, 34, 42, 43}) assertNull(top[slot], "casilla " + slot);

        device = wetMachine("extruder", 8_000, 0, 4_000);
        device.fluids.fill("water", 1_500, false);
        fill(MachineType.BUCKET_OUT, "BUCKET", 3);
        machineMenu();
        assertEquals("menu.fluid.tank fluid Agua amount 1,500 capacity 8,000", names.get(top[28]));
        assertNull(top[29]);
        assertEquals("menu.fluid.tank fluid menu.fluid.empty amount 0 capacity 4,000", names.get(top[33]));
        assertNull(top[34]);
        assertEquals(3, top[43].getAmount());
    }

    @Test void bucketSlotsInAMachine() {
        device = wetMachine("extruder", 8_000, 0, 0);
        fill(MachineType.BUCKET_OUT, "BUCKET", 1);
        MachineMenu menu = machineMenu();
        click(menu, 42, ClickType.LEFT, stacks.of("WATER_BUCKET", 1));
        assertEquals("WATER_BUCKET x1", in(MachineType.BUCKET_IN));
        click(menu, 43, ClickType.LEFT, stacks.of("BUCKET", 1)); // de la salida solo se retira
        assertEquals("BUCKET x1", in(MachineType.BUCKET_OUT));
        clearInvocations(player);
        click(menu, 43, ClickType.LEFT, stacks.air());
        verify(player).setItemOnCursor(argThat(s -> "BUCKET".equals(stacks.kind(s))));
        assertEquals("", in(MachineType.BUCKET_OUT));
    }

    @Test void bucketSlotsOfADryMachineDoNothing() {
        fill(MachineType.BUCKET_OUT, "BUCKET", 1); // solo si antes tuvo depósitos
        MachineMenu menu = machineMenu();
        click(menu, 43, ClickType.LEFT, stacks.air());
        verify(player, never()).setItemOnCursor(any());
        assertEquals("BUCKET x1", in(MachineType.BUCKET_OUT));
    }

    @Test void bucketOnATankIconFillsIt() {
        device = wetMachine("extruder", 8_000, 0, 0);
        MachineMenu menu = machineMenu();
        click(menu, 28, ClickType.SHIFT_LEFT, stacks.of("WATER_BUCKET", 1));
        assertEquals(0, device.fluids.amount(0));
        click(menu, 28, ClickType.LEFT, stacks.of("WATER_BUCKET", 1));
        assertEquals(1_000, device.fluids.amount(0));
        verify(player).setItemOnCursor(argThat(s -> "BUCKET".equals(stacks.kind(s))));
        assertEquals("menu.fluid.tank fluid Agua amount 1,000 capacity 8,000", names.get(top[28]));
    }

    /** El reloj recorre «automática» y cada receta sin ingredientes. */
    @Test void clockPicksAFreeRecipe() {
        device = wetMachine("extruder", 8_000, 0, 1_000);
        MachineMenu menu = machineMenu();
        assertEquals(List.of("menu.machine.pick recipe menu.machine.pick_auto", "menu.machine.pick_hint"), lores.get(top[PROGRESS]));
        click(menu, PROGRESS, ClickType.LEFT, stacks.air());
        assertEquals("extruder/cobble", device.data(MachineType.PICK));
        assertTrue(device.dirty);
        assertEquals("menu.machine.pick recipe item.COBBLESTONE", lores.get(top[PROGRESS]).get(0));
        click(menu, PROGRESS, ClickType.RIGHT, stacks.air()); // el derecho, hacia atrás
        assertNull(device.data(MachineType.PICK));
        click(menu, PROGRESS, ClickType.RIGHT, stacks.air());
        assertEquals("extruder/steam", device.data(MachineType.PICK));
        assertEquals("menu.machine.pick recipe item.PAPER#fluid:steam", lores.get(top[PROGRESS]).get(0)); // solo da un fluido
        click(menu, PROGRESS, ClickType.LEFT, stacks.air());
        assertNull(device.data(MachineType.PICK));
    }

    @Test void clockDoesNothingWithoutFreeRecipes() {
        MachineMenu menu = machineMenu();
        assertNull(lores.get(top[PROGRESS]));
        click(menu, PROGRESS, ClickType.LEFT, stacks.air());
        assertNull(device.data(MachineType.PICK));
        assertFalse(device.dirty);
    }

    @Test void aMachineWithoutRecipesNorOutputsHasTheSameMenu() {
        put(new com.sack.rpgroll.utilities.machine.BareMachine());
        MachineMenu menu = machineMenu();
        for (int slot : new int[] {12, 14, 15, 16, 23, 24, 25}) assertNull(top[slot]);
        click(menu, 11, ClickType.LEFT, stacks.of("DIRT", 3));
        assertEquals("DIRT x3", in(0));
        click(menu, PROGRESS, ClickType.LEFT, stacks.air()); // nada que elegir
        assertNull(device.data("pick"));
    }

    @Test void frontAndRedstoneOnlyWhereTheyExist() {
        MachineMenu plain = machineMenu();
        assertNull(top[48]);
        assertNull(top[50]);
        click(plain, 48, ClickType.LEFT, stacks.air());
        click(plain, 50, ClickType.LEFT, stacks.air());
        assertNull(device.data("front"));
        assertNull(device.data("redstone"));
        put(new com.sack.rpgroll.utilities.machine.WorkMachine() {
            @Override public String id() { return "miner"; }
            @Override public int tier() { return 2; }
            @Override public int inputSlots() { return 0; }
            @Override public int outputSlots() { return 6; }
            @Override public String menu() { return "machine_generic"; }
            @Override public boolean front() { return true; }
            @Override public boolean redstone() { return true; }
        });
        MachineMenu menu = machineMenu();
        assertNull(top[10]); // sin entradas
        assertEquals("menu.machine.front face face.north", names.get(top[48]));
        assertEquals("menu.machine.redstone mode redstone.always", names.get(top[50]));
        click(menu, 48, ClickType.LEFT, stacks.air());
        assertEquals("menu.machine.front face face.south", names.get(top[48]));
        click(menu, 48, ClickType.RIGHT, stacks.air());
        click(menu, 48, ClickType.RIGHT, stacks.air());
        assertEquals("menu.machine.front face face.down", names.get(top[48]));
        click(menu, 50, ClickType.LEFT, stacks.air());
        assertEquals("menu.machine.redstone mode redstone.powered", names.get(top[50]));
        click(menu, 48, ClickType.DOUBLE_CLICK, stacks.air());
        assertEquals("5", device.data("front"));
    }

    // ---- máquinas de varios bloques (4E) ----

    private static com.sack.rpgroll.utilities.device.BlockPos at(int x) {
        return new com.sack.rpgroll.utilities.device.BlockPos("w", x, 2, 3);
    }

    @Test void thePlanSaysWhatIsMissing() {
        var body = new com.sack.rpgroll.utilities.multiblock.Body(com.sack.rpgroll.utilities.multiblock.Pattern.parse(
                List.of(List.of("C#")), java.util.Map.of('#', "frame")), 1, true);
        put(new com.sack.rpgroll.utilities.machine.MachineType(new com.sack.rpgroll.utilities.api.MachineSpec("big", 3, 3, false),
                com.sack.rpgroll.utilities.energy.EnergyConfig.DEFAULTS, () -> recipes, () -> items, d -> { },
                () -> com.sack.rpgroll.utilities.block.BlockLook.of("big"), () -> fluids, java.util.random.RandomGenerator::getDefault, false, body));
        machineMenu();
        assertNull(top[48]); // sin plano no hay botón
        var need = new java.util.LinkedHashMap<com.sack.rpgroll.utilities.device.BlockPos, com.sack.rpgroll.utilities.multiblock.Multiblocks.Need>();
        need.put(at(2), com.sack.rpgroll.utilities.multiblock.Multiblocks.Need.MISSING);
        need.put(at(3), com.sack.rpgroll.utilities.multiblock.Multiblocks.Need.BLOCKED);
        need.put(at(4), com.sack.rpgroll.utilities.multiblock.Multiblocks.Need.FOREIGN);
        List<Object> shown = new java.util.ArrayList<>();
        blueprint = new MachineMenu.Blueprint() {
            @Override public java.util.Map<com.sack.rpgroll.utilities.device.BlockPos, com.sack.rpgroll.utilities.multiblock.Multiblocks.Need> missing(
                    com.sack.rpgroll.utilities.device.Device d) { return need; }
            @Override public String piece(com.sack.rpgroll.utilities.device.Device d, com.sack.rpgroll.utilities.device.BlockPos p) { return "frame"; }
            @Override public void show(org.bukkit.entity.Player p, com.sack.rpgroll.utilities.device.Device d) { shown.add(d); }
        };
        device.standing = com.sack.rpgroll.utilities.device.Device.Standing.INCOMPLETE;
        MachineMenu menu = machineMenu();
        assertEquals("menu.machine.plan", names.get(top[48]));
        assertEquals(List.of("menu.machine.plan_missing count 3 piece frame", "menu.machine.plan_blocked count 1",
                "menu.machine.plan_foreign count 1", "menu.machine.plan_hint"), lores.get(top[48]));
        click(menu, 48, ClickType.LEFT, stacks.air());
        assertEquals(List.of(device), shown);
        verify(player).closeInventory();
        need.clear();
        device.standing = com.sack.rpgroll.utilities.device.Device.Standing.WAITING;
        machineMenu();
        assertEquals(List.of("menu.machine.plan_waiting"), lores.get(top[48]));
        device.standing = com.sack.rpgroll.utilities.device.Device.Standing.WHOLE;
        menu = machineMenu();
        assertEquals(List.of("menu.machine.plan_whole"), lores.get(top[48]));
        click(menu, 48, ClickType.LEFT, stacks.air());
        assertEquals(1, shown.size()); // entera no hay nada que enseñar
    }

    // --- Los pedidos ---

    private final com.sack.rpgroll.utilities.order.Orders orders = mock(com.sack.rpgroll.utilities.order.Orders.class);

    private void turn(Turn.Phase phase) { Turn.set(device, new Turn.Held(UUID.randomUUID(), UUID.randomUUID(), phase, "", 0, 0, 0)); }

    @Test void withoutOrdersThereIsNoButton() {
        machineMenu();
        assertNull(names.get(top[46]));
        machineMenu(orders);
        assertEquals("menu.machine.orders mode menu.machine.orders_share", names.get(top[46]));
        assertNull(names.get(top[52]));
    }

    @Test void itsOwnerDecides() {
        MachineMenu menu = machineMenu(orders);
        click(menu, 46, ClickType.LEFT, stacks.air());
        assertEquals("menu.machine.orders mode menu.machine.orders_free_only", names.get(top[46]));
        click(menu, 46, ClickType.RIGHT, stacks.air());
        click(menu, 46, ClickType.RIGHT, stacks.air());
        assertEquals(Turn.Mode.NO, Turn.mode(device));
        device = machine("crusher", 3, 1, UUID.randomUUID());
        menu = machineMenu(orders);
        click(menu, 46, ClickType.LEFT, stacks.air());
        turn(Turn.Phase.HELD);
        click(menu, 52, ClickType.LEFT, stacks.air());
        assertEquals(Turn.Mode.SHARE, Turn.mode(device));
        verify(orders, never()).release(any(), any());
    }

    @Test void workingForAnOrderItsSlotsAreNotTouched() {
        fill(0, "RAW_IRON", 5);
        fill(MachineType.OUTPUT, "PAPER#dust_iron", 5);
        fill(MachineType.UPGRADE, SPEED, 1);
        MachineMenu menu = machineMenu(orders);
        turn(Turn.Phase.HELD); // después de abrirlo
        click(menu, 10, ClickType.LEFT, stacks.air());
        click(menu, 14, ClickType.LEFT, stacks.air());
        shiftFromPlayer(menu, stacks.of("RAW_IRON", 5));
        verify(player, never()).setItemOnCursor(any());
        verify(lang, times(2)).send(player, "menu.machine.held");
        assertEquals("RAW_IRON x5", in(0));
        assertEquals("PAPER#dust_iron x5", in(MachineType.OUTPUT));
        click(menu, 37, ClickType.LEFT, stacks.air());
        verify(player).setItemOnCursor(argThat(s -> SPEED.equals(stacks.kind(s))));
        turn(Turn.Phase.ASKED);
        click(menu, 14, ClickType.LEFT, stacks.air());
        assertEquals("", in(MachineType.OUTPUT), "lo suyo, sí");
    }

    @Test void itsTankIsNotTouchedEither() {
        device = wetMachine("mixer", 8_000, 0, 8_000);
        MachineMenu menu = machineMenu(orders);
        turn(Turn.Phase.HELD);
        click(menu, 28, ClickType.LEFT, stacks.of("WATER_BUCKET", 1));
        verify(lang).send(player, "menu.machine.held");
    }

    @Test void itSaysWhoItWorksForAndLetsGo() {
        turn(Turn.Phase.HELD);
        MachineMenu menu = machineMenu(orders);
        assertEquals("menu.machine.working", names.get(top[52]));
        assertEquals(List.of("menu.machine.working_away", "menu.machine.release_away_hint"), lores.get(top[52]));
        var order = com.sack.rpgroll.utilities.order.TestOrders.of(player.getUniqueId(),
                new com.sack.rpgroll.utilities.order.Plan("STICK", 12, com.sack.rpgroll.utilities.order.Plan.Verdict.OK, List.of(), java.util.Map.of(), java.util.Map.of(), java.util.Map.of(), 0),
                com.sack.rpgroll.utilities.order.Order.State.WORKING, com.sack.rpgroll.utilities.order.Order.Why.NONE);
        when(orders.workingFor(device)).thenReturn(java.util.Optional.of(order));
        menu.refreshEnergy();
        assertEquals(List.of("menu.orders.who name Sack", "menu.machine.working_on count 12 item item.STICK", "menu.machine.release_hint"), lores.get(top[52]));
        click(menu, 52, ClickType.LEFT, stacks.air());
        verify(lang).send(player, "menu.machine.release_full");
        when(orders.release(eq(device), any())).thenAnswer(i -> {
            Turn.set(device, null);
            return true;
        });
        click(menu, 52, ClickType.LEFT, stacks.air());
        assertNull(names.get(top[52]));
        turn(Turn.Phase.ASKED);
        menu.refreshEnergy();
        assertEquals("menu.machine.asked", names.get(top[52]));
    }
}
