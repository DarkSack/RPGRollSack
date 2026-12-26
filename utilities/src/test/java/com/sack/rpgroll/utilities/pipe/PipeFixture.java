package com.sack.rpgroll.utilities.pipe;

import java.util.function.Predicate;
import java.util.Map;
import java.util.List;
import com.sack.rpgroll.utilities.fluid.FluidsConfig;
import com.sack.rpgroll.utilities.fluid.FluidDef;
import com.sack.rpgroll.utilities.fluid.Experience;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.api.TankSpec;
import com.sack.rpgroll.utilities.api.FluidRole;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.device.FakeStacks;
import org.bukkit.Material;

import java.util.HashMap;
import java.util.UUID;
import java.util.function.BiConsumer;

/** Piezas de tubería para las pruebas, en el mundo «w». */
final class PipeFixture {
    static final FakeStacks STACKS = new FakeStacks();
    static final UUID OWNER = new UUID(0, 1);
    static final PipeType PIPE = new PipeType(TestBlocks.def("item_pipe", "{type: pipe, tier: 1}"), () -> BlockLook.of("item_pipe"));

    static final FluidsConfig CONFIG = new FluidsConfig(Map.of("water", fluid("water"), "lava", fluid("lava"), "experience", fluid("experience")), List.of());
    static final ConduitType FLUIDS = conduit("conduit_fluid", 2, "fluid");
    static final ConduitType XP = conduit("conduit_xp", 2, "experience");
    static final ConduitType UNIVERSAL = conduit("conduit_universal", 3, "item, fluid, experience, energy");
    /** Un depósito mixto que admite todo, con sus ranuras de cubo. */
    static final DeviceType TANK = wet(9, f -> true, new TankSpec(FluidRole.BUFFER, 16_000));
    /** Como el encantador: solo experiencia. */
    static final DeviceType ENCHANTER = wet(18, Experience.FLUID::equals, new TankSpec(FluidRole.INPUT, 8_000));

    static final LinkType SENDER = link("wireless_transmitter", 4, "send", "world");
    static final LinkType RECEIVER = link("wireless_receiver", 4, "receive", "world");
    static final LinkType PORTAL = link("dimensional_connector", 5, "both", "dimensional");
    static final BridgeType BRIDGE = new BridgeType(TestBlocks.def("network_bridge", "{type: bridge, tier: 2}"), EnergyConfig.DEFAULTS,
            () -> BlockLook.of("network_bridge"), d -> true);
    static final SignalType SIGNAL = new SignalType(TestBlocks.def("signal_cable", "{type: signal, tier: 2}"), () -> BlockLook.of("signal_cable"));

    static final IndexerType INDEXER = new IndexerType(TestBlocks.def("indexer", "{type: indexer, tier: 4}"), () -> BlockLook.of("indexer"));

    static final com.sack.rpgroll.utilities.recipe.RecipeItems ITEMS = new com.sack.rpgroll.utilities.recipe.RecipeItems(id -> java.util.Optional.empty(),
            s -> java.util.Optional.of(STACKS.kind(s)), s -> false, m -> STACKS.of(m.name(), 1), STACKS);

    private PipeFixture() {}

    static Crossings crossings(com.sack.rpgroll.utilities.world.WorldAccess world, java.util.function.LongSupplier now) {
        return crossings(world, now, new com.sack.rpgroll.utilities.device.ChunkIndex());
    }

    /** Con sus enlaces: 512 bloques y los mundos «w» y «w_nether». */
    static Crossings crossings(com.sack.rpgroll.utilities.world.WorldAccess world, java.util.function.LongSupplier now,
                               com.sack.rpgroll.utilities.device.ChunkIndex index) {
        return new Crossings(world, now, () -> ITEMS, STACKS, new Links(index, () -> new Links.Rules(512, java.util.Set.of("w", "w_nether")),
                (a, b) -> a.owner.equals(b.owner)), index::all, d -> false);
    }

    static LinkType link(String id, int tier, String role, String reach) {
        return new LinkType(TestBlocks.def(id, "{type: link, tier: " + tier + ", role: " + role + ", reach: " + reach + "}"),
                EnergyConfig.DEFAULTS, () -> BlockLook.of(id), d -> true);
    }

    private static FluidDef fluid(String id) { return new FluidDef(id, Map.of(), 0, null, null); }

    static ConduitType conduit(String id, int tier, String carries) {
        return new ConduitType(TestBlocks.def(id, "{type: conduit, tier: " + tier + ", carries: [" + carries + "]}"), EnergyConfig.DEFAULTS,
                () -> BlockLook.of(id));
    }

    static DeviceType wet(int slots, Predicate<String> accepts, TankSpec... tanks) {
        return new DeviceType() {
            @Override public String id() { return "wet"; }
            @Override public int tier() { return 1; }
            @Override public Material carrier() { return null; }
            @Override public int inventorySize() { return slots; }
            @Override public List<TankSpec> tanks() { return List.of(tanks); }
            @Override public boolean acceptsFluid(DeviceView d, int tank, String fluid) { return accepts.test(fluid); }
        };
    }

    static EndType end(String type, BiConsumer<Device, EndType> work) {
        String rate = type.equals("inserter") ? "" : ", rate: " + (type.equals("transfer_node") ? 64 : 16);
        return new EndType(TestBlocks.def(type, "{type: " + type + ", tier: 1" + rate + "}"), () -> BlockLook.of(type), work, s -> "filter_advanced".equals(STACKS.kind(s)));
    }

    /** Una caja con {@code slots} ranuras, sin energía; con {@code null}, una pieza sin inventario. */
    record Box(int slots, EnergySpec spec) implements DeviceType {
        Box(int slots) { this(slots, null); }
        static Box cable() { return new Box(0, new EnergySpec(0, 100, 100, EnergyRole.CABLE, 0)); }
        static Box battery() { return new Box(0, new EnergySpec(1000, 10, 10, EnergyRole.STORAGE, 0)); }
        @Override public String id() { return "box"; }
        @Override public int tier() { return 1; }
        @Override public Material carrier() { return null; }
        @Override public int inventorySize() { return slots; }
        @Override public EnergySpec energy() { return spec; }
    }

    static BlockPos at(int x, int y, int z) { return new BlockPos("w", x, y, z); }

    static Device device(DeviceType t, BlockPos p, UUID owner) {
        return new Device(UUID.randomUUID(), t, p, owner, "TRUSTED", DeviceState.OFF, new HashMap<>(),
                new DeviceInventory(t.inventorySize(), STACKS));
    }

    static Device device(DeviceType t, int x, int y, int z) { return device(t, at(x, y, z), OWNER); }
}
