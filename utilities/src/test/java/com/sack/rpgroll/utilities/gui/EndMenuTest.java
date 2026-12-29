package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.utilities.pipe.Valves;
import com.sack.rpgroll.utilities.pipe.ValveType;
import com.sack.rpgroll.utilities.pipe.FluidRoutes;
import com.sack.rpgroll.utilities.pipe.ConduitType;
import com.sack.rpgroll.utilities.pipe.Carry;
import com.sack.rpgroll.utilities.fluid.TankType;
import com.sack.rpgroll.gui.listener.GUIListener;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.machine.Filter;
import com.sack.rpgroll.utilities.machine.Filter.Part;
import com.sack.rpgroll.utilities.network.DeviceGrid;
import com.sack.rpgroll.utilities.pipe.EndType;
import com.sack.rpgroll.utilities.pipe.EndWork;
import com.sack.rpgroll.utilities.pipe.EndWork.Why;
import com.sack.rpgroll.utilities.pipe.PipeRoutes.Priority;
import com.sack.rpgroll.utilities.pipe.PipeStats;
import com.sack.rpgroll.utilities.pipe.PipeType;
import com.sack.rpgroll.utilities.pipe.Pipes;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.world.Front;
import com.sack.rpgroll.utilities.world.Redstone;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.inventory.ClickType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** El menú de los extremos y el de la red. */
class EndMenuTest extends MachineMenuFixture {
    private static final String CARD = "PAPER#filter_advanced";
    private final EndWork work = mock(EndWork.class);
    private long now;
    private final PipeStats stats = new PipeStats(() -> now);

    @BeforeEach void cards() {
        stacks.max = k -> k.equals(CARD) ? 1 : 64;
        when(work.why(any())).thenReturn(Why.EMPTY);
        when(trust.trusted(any())).thenReturn(new java.util.concurrent.CompletableFuture<>());
    }

    private EndMenu menu(String type) {
        put(end(type));
        return show();
    }

    private EndType end(String type) {
        String rate = type.equals("inserter") ? "" : ", rate: 16";
        return new EndType(TestBlocks.def(type, "{type: " + type + ", tier: 1" + rate + "}"), () -> BlockLook.of(type), (d, t) -> { },
                s -> CARD.equals(stacks.kind(s)));
    }

    private EndMenu show() {
        EndMenu m = new EndMenu(player, device, lang, index, trust, Runnable::run, (p, d) -> allowed,
                new EndMenu.Tools(work, stats, () -> items, stacks));
        m.open();
        return m;
    }

    private void left(EndMenu m, int slot) { click(m, slot, ClickType.LEFT, stacks.air()); }

    private void right(EndMenu m, int slot) { click(m, slot, ClickType.RIGHT, stacks.air()); }

    @Test void eachOneShowsOnlyWhatItDoes() {
        EndMenu m = menu("extractor");
        assertEquals("end_extractor", EndMenu.background((EndType) device.type));
        assertEquals("menu.end.turns", names.get(top[38]));
        assertNull(top[39]);
        left(m, 38);
        left(m, 39);
        assertTrue(EndWork.balanced(device));
        assertEquals("menu.end.balanced", names.get(top[38]));
        assertEquals(Priority.NORMAL, EndWork.priority(device));

        m = menu("inserter");
        assertEquals("end_inserter", EndMenu.background((EndType) device.type));
        assertNull(top[38]);
        assertEquals("menu.end.priority priority menu.end.priority_normal", names.get(top[39]));
        left(m, 38);
        left(m, 39);
        assertFalse(EndWork.balanced(device));
        assertEquals("menu.end.priority priority menu.end.priority_low", names.get(top[39]));

        menu("transfer_node");
        assertEquals("end_node", EndMenu.background((EndType) device.type));
        assertNotNull(names.get(top[38]));
        assertNotNull(names.get(top[39]));
    }

    @Test void theFilterTheSignalAndTheFront() {
        EndMenu m = menu("extractor");
        assertEquals("menu.end.only", names.get(top[36]));
        left(m, 36);
        assertEquals("menu.end.except", names.get(top[36]));
        assertTrue(Filter.except(device));
        left(m, 43);
        assertEquals(Redstone.POWERED, Redstone.of(device));
        left(m, 44);
        assertEquals("menu.machine.front face face.south", names.get(top[44]));
        right(m, 44);
        right(m, 44);
        assertEquals(5, Front.face(device));
        left(m, 53);
        assertInstanceOf(AccessMenu.class, GUIListener.getActiveGUI(player));
    }

    @Test void itSaysHowItIsAndHowMuchItMoved() {
        EndMenu m = menu("extractor");
        stats.record(device, 48);
        m.refreshEnergy();
        assertEquals("menu.end.why.empty", names.get(top[45]));
        assertEquals(List.of("menu.end.moved count 48"), lores.get(top[45]));
        when(work.why(any())).thenReturn(Why.WORKING);
        menu("inserter");
        assertEquals("menu.end.why.ready", names.get(top[45])); // un insertador espera: no trabaja solo
        when(work.why(any())).thenReturn(Why.FULL);
        show();
        assertEquals("menu.end.why.chest_full", names.get(top[45]));
    }

    @Test void nineMarksWithoutTheCard() {
        EndMenu m = menu("extractor");
        verify(click(m, 9, ClickType.LEFT, stacks.of("STONE", 9)), never()).setCursor(any());
        click(m, 17, ClickType.RIGHT, stacks.of("DIRT", 1));
        click(m, 18, ClickType.LEFT, stacks.of("SAND", 1));
        assertEquals("STONE", stacks.kind(top[9]));
        assertEquals(2, Filter.marks(device, 27).stream().filter(x -> x != null).count());
        assertEquals("menu.end.no_mark", names.get(top[0]));
        assertEquals(List.of("menu.end.no_mark_card"), lores.get(top[0]));
        left(m, 0);
        left(m, 6);
        right(m, 9);                                   // sin la tarjeta no hay nada que elegir: la borra
        assertNull(Filter.marks(device, 27).getFirst());
        assertEquals("menu.end.card", names.get(top[41]));
        ownInventoryKeepsSimpleClicks(m);
    }

    @Test void theCardGoesInAndComesOut() {
        EndMenu m = menu("extractor");
        click(m, 41, ClickType.LEFT, stacks.of("STONE", 4));
        assertFalse(((EndType) device.type).advanced(device));
        click(m, 41, ClickType.LEFT, stacks.of(CARD, 1));
        assertTrue(((EndType) device.type).advanced(device));
        assertEquals(CARD, stacks.kind(top[41]));
        click(m, 35, ClickType.LEFT, stacks.of("SAND", 1));
        assertEquals("SAND", stacks.kind(top[35]));
        left(m, 41);
        verify(player).setItemOnCursor(argThat(s -> CARD.equals(stacks.kind(s))));
        assertNull(top[35]);
        shiftFromPlayer(m, stacks.of("STONE", 1));
        assertEquals("", in(0));
        shiftFromPlayer(m, stacks.of(CARD, 1));
        assertEquals("SAND", stacks.kind(top[35]));    // las de más seguían ahí
    }

    @Test void theChosenMarkHasItsAmountAndItsParts() {
        EndMenu m = menu("extractor");
        fill(0, CARD, 1);
        click(m, 20, ClickType.LEFT, stacks.of("IRON_SWORD", 1));
        left(m, 6);
        assertEquals(0, Filter.marks(device, 27).get(11).amount()); // sin elegirla no hay botones
        assertEquals(List.of("menu.end.choose_hint"), lores.get(top[0]));
        right(m, 20);
        assertEquals("IRON_SWORD", stacks.kind(top[0]));
        assertEquals("menu.end.amount_none", names.get(top[6]));
        click(m, 6, ClickType.SHIFT_LEFT, stacks.air());
        left(m, 6);
        right(m, 6);
        right(m, 6);
        assertEquals("menu.end.amount_keep number 63", names.get(top[6]));
        left(m, 4);
        assertEquals("menu.end.part_wear mode menu.end.ignored", names.get(top[4]));
        assertEquals("menu.end.part_name mode menu.end.checked", names.get(top[2]));
        assertEquals(new Filter.Mark("k:IRON_SWORD", Set.of(Part.WEAR), 63), Filter.marks(device, 27).get(11));
        assertEquals(List.of("menu.end.amount_keep number 63", "menu.end.part_wear mode menu.end.ignored"), lores.get(top[20]));
        right(m, 20);                                  // otra vez: ya no está elegida
        assertEquals("menu.end.no_mark", names.get(top[0]));
        right(m, 20);
        left(m, 20);                                   // borrarla también
        assertEquals("menu.end.no_mark", names.get(top[0]));
        assertNull(Filter.marks(device, 27).get(11));
    }

    @Test void nothingWithoutAccessNorFromAfar() {
        EndMenu m = menu("transfer_node");
        fill(0, CARD, 1);
        allowed = false;
        left(m, 41);
        assertEquals(CARD + " x1", in(0));
        verify(player).closeInventory();
        shiftFromPlayer(m, stacks.of(CARD, 1));
        allowed = true;
        location = new org.bukkit.Location(null, 100, 2, 3);
        left(m, 36);
        assertFalse(Filter.except(device));
    }

    @Test void oddClicksDoNothing() {
        EndMenu m = menu("transfer_node");
        for (ClickType t : List.of(ClickType.NUMBER_KEY, ClickType.DOUBLE_CLICK, ClickType.DROP, ClickType.SWAP_OFFHAND)) {
            for (int slot = -1; slot < 54; slot++) click(m, slot, t, stacks.of("STONE", 9));
        }
        assertEquals("", in(0));
        assertTrue(device.data.isEmpty());
    }

    // --- La red ---

    @Test void theNetworkListsItsEndsInPages() {
        DeviceGrid grid = new DeviceGrid(Pipes::part, Pipes::closed);
        PipeType pipe = new PipeType(TestBlocks.def("pipe_item", "{type: pipe, tier: 1}"), () -> BlockLook.of("pipe_item"));
        Device tube = null;
        Device first = null;
        for (int x = 0; x < 25; x++) {
            Device t = at(pipe, x, 0);
            grid.activate(t);
            if (tube == null) tube = t;
            for (int z : new int[]{-1, 1}) {
                Device e = at(end("extractor"), x, z);
                Front.set(e, 4);
                grid.activate(e);
                if (first == null) first = e;
            }
        }
        stats.record(first, 5);
        NetMenu m = new NetMenu(player, tube, lang, net(grid));
        m.open();
        assertEquals(List.of("menu.end.why.empty", "menu.end.moved count 5", "menu.pipe_network.at x 0 y 0 z -1"), lores.get(top[0]));
        assertEquals("PAPER#extractor", stacks.kind(top[44]));
        assertEquals(List.of("menu.pipe_network.pipes count 25", "menu.pipe_network.ends count 50", "menu.pipe_network.stores count 0", "menu.pipe_network.machines count 0"),
                lores.get(top[49]));
        assertNull(top[45]);
        click(m, 53, ClickType.LEFT, stacks.air());
        assertEquals("PAPER#extractor", stacks.kind(top[4]));
        assertNull(top[5]);
        assertNull(top[53]);
        click(m, 45, ClickType.LEFT, stacks.air());
        assertNotNull(top[44]);
        grid.deactivate(tube);                          // la pieza salió: se ve vacía y no falla
        m.refreshEnergy();
        assertNull(top[0]);
    }

    private NetMenu.Tools net(DeviceGrid grid, FluidRoutes... liquids) {
        return new NetMenu.Tools(grid, work, stats, List.of(liquids), valves, id -> stacks.of("PAPER#" + id, 1), fluidIcons, List.of(), null, null);
    }

    private final Valves valves = new Valves(new com.sack.rpgroll.utilities.world.FakeWorld(), () -> now);

    @Test void aLiquidNetworkShowsItsTanksAndItsValves() {
        DeviceGrid items = new DeviceGrid(Pipes::part, Pipes::closed);
        DeviceGrid grid = new DeviceGrid(d -> Pipes.part(d, Carry.FLUID, () -> fluids), Pipes::closed, Pipes::apart);
        FluidRoutes routes = new FluidRoutes(Carry.FLUID, grid, (a, b) -> true, (a, b) -> { }, () -> now, valves,
                new com.sack.rpgroll.utilities.pipe.Crossings(new com.sack.rpgroll.utilities.world.FakeWorld(), () -> now, () -> null, null,
                        new com.sack.rpgroll.utilities.pipe.Links(new com.sack.rpgroll.utilities.device.ChunkIndex(), () -> null, (a, b) -> true), List::of, d -> false));
        ConduitType conduit = new ConduitType(TestBlocks.def("conduit_fluid", "{type: conduit, tier: 2, carries: [fluid]}"),
                com.sack.rpgroll.utilities.energy.EnergyConfig.DEFAULTS, () -> BlockLook.of("conduit_fluid"));
        TankType tank = new TankType(TestBlocks.def("tank_basic", "{type: tank, tier: 1, capacity: 8000}"), () -> BlockLook.of("tank_basic"),
                () -> fluids, () -> items(), d -> { });
        Device tube = at(conduit, 1, 0);
        Device from = at(tank, 0, 0);
        Device to = at(tank, 1, -1);
        Device valve = at(new ValveType(TestBlocks.def("valve", "{type: valve, tier: 2}"), () -> BlockLook.of("valve"), valves), 2, 0);
        List.of(tube, from, to, valve).forEach(grid::activate);
        from.fluids.fill("water", 4_000, false);
        while (com.sack.rpgroll.utilities.machine.Faces.mode(from, 2) != com.sack.rpgroll.utilities.machine.Faces.Mode.OUT) com.sack.rpgroll.utilities.machine.Faces.cycle(from, 2);
        assertEquals(250, routes.send(from, 2, "water", 250));
        NetMenu m = new NetMenu(player, tube, lang, net(items, routes));
        m.open();
        assertEquals(List.of("menu.fluid.tank fluid Agua amount 4,000 capacity 8,000", "menu.pipe_network.flow given 250 received 0",
                "menu.pipe_network.why.gives", "menu.pipe_network.at x 0 y 0 z 0"), lores.get(top[0]));
        assertEquals(List.of("menu.fluid.tank fluid Agua amount 250 capacity 8,000", "menu.pipe_network.flow given 0 received 250",
                "menu.pipe_network.why.ready", "menu.pipe_network.at x 1 y 0 z -1"), lores.get(top[1]));
        assertEquals(List.of("menu.valve.why.open", "menu.valve.moved amount 0", "menu.pipe_network.at x 2 y 0 z 0"), lores.get(top[2]));
        assertEquals(List.of("menu.pipe_network.liquid kind pipe.kind.fluid pieces 1 tanks 2 valves 1"), lores.get(top[49]));
        assertNull(top[3]);
    }

    private com.sack.rpgroll.utilities.recipe.RecipeItems items() { return items; }

    private Device at(com.sack.rpgroll.utilities.api.DeviceType t, int x, int z) {
        return new Device(UUID.randomUUID(), t, new BlockPos("w", x, 0, z), player.getUniqueId(), "PUBLIC",
                com.sack.rpgroll.utilities.api.DeviceState.OFF, new HashMap<>(), new DeviceInventory(t.inventorySize(), stacks));
    }

    /** Todo lo que piden los dos menús está en los tres idiomas. */
    @Test void everyTextExists() {
        for (String l : List.of("es", "en", "pt_BR")) {
            YamlConfiguration y = YamlConfiguration.loadConfiguration(new File("src/main/resources/lang/" + l + ".yml"));
            for (Why w : Why.values()) assertNotNull(y.getString("menu.end.why." + w.id()), l + " " + w);
            for (String k : List.of("why.ready", "why.chest_full", "only", "except", "marks_hint", "choose_hint", "turns", "turns_hint", "balanced",
                    "balanced_hint", "priority", "priority_high", "priority_normal", "priority_low", "priority_hint", "card", "card_hint",
                    "front_hint", "part_name", "part_enchantments", "part_wear", "checked", "ignored", "amount_none", "amount_keep",
                    "amount_limit", "amount_both", "no_mark", "no_mark_card", "amount_hint", "amount_fast", "moved")) assertNotNull(y.getString("menu.end." + k), l + " " + k);
            for (String k : List.of("title", "info", "pipes", "ends", "machines", "end", "at", "previous", "next", "flow", "liquid",
                    "why.gives", "why.ready", "why.full", "why.unused", "why.closed", "why.fixed", "why.no_permission", "why.nothing")) {
                assertNotNull(y.getString("menu.pipe_network." + k), l + " " + k);
            }
            for (String k : List.of("pipe.no_permission", "pipe.closed", "pipe.network", "pipe.liquid", "pipe.kind.fluid", "pipe.kind.experience", "item.flow_meter.name", "device.switch.open",
                    "device.switch.closed", "material.filter_advanced.name")) assertNotNull(y.getString(k), l + " " + k);
        }
    }
}
