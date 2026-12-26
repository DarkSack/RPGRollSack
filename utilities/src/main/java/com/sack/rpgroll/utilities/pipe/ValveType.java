package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import org.bukkit.Material;

import java.util.Arrays;
import java.util.function.Supplier;

/** Válvula (tipo {@code valve} de blocks/): separa dos redes de líquidos o de experiencia y deja pasar lo que diga su menú. */
public final class ValveType implements DeviceType {
    /** El único líquido que cruza; sin él, cualquiera. */
    public static final String FLUID = "fluid";
    static final String LIMIT = "limit";
    private static final String CLOSED = "closed";

    private final BlockDef def;
    private final Supplier<BlockLook> look;
    private final Valves valves;

    public ValveType(BlockDef def, Supplier<BlockLook> look, Valves valves) {
        this.def = def;
        this.look = look;
        this.valves = valves;
    }

    public static boolean closed(DeviceView d) { return d.data(CLOSED) != null; }

    public static void toggle(DeviceView d) { d.data(CLOSED, closed(d) ? null : "1"); }

    /** mB por segundo; 0 = sin límite, también si lo guardado ya no es uno de {@link Valves#LIMITS}. */
    public static long limit(DeviceView d) {
        String s = d.data(LIMIT);
        return Arrays.stream(Valves.LIMITS).filter(n -> String.valueOf(n).equals(s)).findFirst().orElse(0);
    }

    public static void cycleLimit(DeviceView d, int step) {
        int at = Arrays.binarySearch(Valves.LIMITS, limit(d));
        long next = Valves.LIMITS[Math.floorMod(at + step, Valves.LIMITS.length)];
        d.data(LIMIT, next == 0 ? null : String.valueOf(next));
    }

    /** Si está entre dos conductos que también llevan objetos o energía: eso no la cruza. */
    public static boolean cuts(Device valve, ChunkIndex index) {
        int n = 0;
        for (BlockPos p : valve.pos.neighbours()) {
            if (index.at(p).filter(d -> d.type instanceof ConduitType t && (t.carries().contains(Carry.ITEM)
                    || t.carries().contains(Carry.ENERGY))).isPresent()) n++;
        }
        return n > 1;
    }

    @Override public void tick(DeviceView d, long elapsed) {
        DeviceState is = valves.open((Device) d) ? DeviceState.ON : DeviceState.OFF; // la base crea todos los dispositivos
        if (d.state() != is) d.setState(is);
    }

    @Override public String id() { return def.id(); }
    @Override public int tier() { return def.tier(); }
    @Override public String itemModel() { return look.get().model(); }
    @Override public String model(DeviceState s) { return s == DeviceState.ON ? look.get().modelOn() : look.get().model(); }
    @Override public int tickInterval() { return 10; }
    @Override public Material carrier() { return Material.BARRIER; }
    @Override public boolean plainDrop() { return true; }
    @Override public float displayScale() { return 1.0f; }
}
