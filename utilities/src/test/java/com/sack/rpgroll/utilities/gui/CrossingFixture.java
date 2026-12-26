package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.device.DeviceRow;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.pipe.BridgeType;
import com.sack.rpgroll.utilities.pipe.Crossings;
import com.sack.rpgroll.utilities.pipe.LinkType;
import com.sack.rpgroll.utilities.pipe.Links;
import com.sack.rpgroll.utilities.world.FakeWorld;
import org.junit.jupiter.api.BeforeEach;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/** Lo que comparten las pruebas de los menús de enlaces y puentes. */
abstract class CrossingFixture extends MachineMenuFixture {
    static final LinkType SENDER = link("wireless_transmitter", "send", "world");
    static final LinkType RECEIVER = link("wireless_receiver", "receive", "world");
    static final LinkType PORTAL = link("dimensional_connector", "both", "dimensional");
    static final BridgeType BRIDGE = new BridgeType(TestBlocks.def("network_bridge", "{type: bridge, tier: 2}"), EnergyConfig.DEFAULTS,
            () -> BlockLook.of("network_bridge"), d -> true);
    final FakeWorld world = new FakeWorld();
    final Links links = new Links(index, () -> new Links.Rules(512, Set.of("w", "w_nether")), (a, b) -> a.owner.equals(b.owner));
    final Crossings crossings = new Crossings(world, () -> world.now, () -> items, stacks, links, index::all, d -> false);
    final List<Device> relinked = new ArrayList<>();
    final List<Device> opened = new ArrayList<>();
    final List<DeviceRow> rows = new ArrayList<>();
    final Map<String, DeviceType> types = Map.of(RECEIVER.id(), RECEIVER, PORTAL.id(), PORTAL);
    final CrossingMenu.Tools tools = new CrossingMenu.Tools(crossings, links, () -> items, stacks, relinked::add,
            d -> CompletableFuture.completedFuture(List.copyOf(rows)), id -> Optional.ofNullable(types.get(id)), (p, d) -> opened.add(d));

    static LinkType link(String id, String role, String reach) {
        return new LinkType(TestBlocks.def(id, "{type: link, tier: 4, role: " + role + ", reach: " + reach + "}"), EnergyConfig.DEFAULTS,
                () -> BlockLook.of(id), d -> true);
    }

    @BeforeEach void quietTrust() {
        when(trust.trusted(any())).thenReturn(new CompletableFuture<>());
    }

    /** Un receptor del dueño, en la base y, si {@code loaded}, en juego. */
    Device receiver(DeviceType t, String w, int x, boolean loaded) { return receiver(t, w, x, device.owner, loaded); }

    Device receiver(DeviceType t, String w, int x, UUID owner, boolean loaded) {
        Device d = new Device(UUID.randomUUID(), t, new BlockPos(w, x, 70, 7), owner, "TRUSTED", DeviceState.OFF, new HashMap<>(),
                new DeviceInventory(0, stacks));
        if (t == PORTAL) LinkType.flip(d);
        rows.add(d.toRow());
        if (loaded) index.put(d);
        return d;
    }
}
