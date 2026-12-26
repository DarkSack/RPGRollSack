package com.sack.rpgroll.utilities.pipe;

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

    private PipeFixture() {}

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
