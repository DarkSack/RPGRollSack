package com.sack.rpgroll.utilities.world;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.world.ZoneWorld.Counted;
import org.bukkit.Material;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;

/** El detector: da señal de redstone según cuántos jugadores, monstruos, animales o ítems hay en su zona. */
public final class DetectorType implements DeviceType {
    public static final int MAX = 64;
    private static final String WHAT = "detector_counts";
    private static final String FEWER = "detector_fewer";
    private static final String NUMBER = "detector_number";
    private static final int SIGNAL = 15;

    private final BlockDef def;
    private final EnergySpec energy;
    private final ZoneWorld world;
    private final Supplier<BlockLook> look;
    /** Lo que contó cada uno en su última pasada, para su menú. No se guarda. */
    private final Map<DeviceView, Integer> seen = new WeakHashMap<>();

    public DetectorType(BlockDef def, EnergyConfig energy, ZoneWorld world, Supplier<BlockLook> look) {
        EnergyConfig.Tier t = energy.tier(def.tier());
        this.def = def;
        this.energy = new EnergySpec(t.capacity(), t.transfer(), 0, EnergyRole.CONSUMER, 0);
        this.world = world;
        this.look = look;
    }

    @Override public String id() { return def.id(); }
    @Override public int tier() { return def.tier(); }
    /** El único bloque que guarda la potencia que se le ponga; es opaco, así que su modelo lleva luz propia. */
    @Override public Material carrier() { return Material.TARGET; }
    @Override public int tickInterval() { return 20; }
    @Override public boolean essential() { return false; }
    @Override public EnergySpec energy() { return energy; }
    @Override public String model(DeviceState s) { return s == DeviceState.PROCESSING ? look.get().modelOn() : null; }
    @Override public String itemModel() { return look.get().model(); }

    /** El fondo de su menú, sin el prefijo del módulo. */
    public String menu() { return look.get().menu(); }

    public static Counted counted(DeviceView d) {
        String s = d.data(WHAT);
        for (Counted c : Counted.values()) if (c.name().equals(s)) return c;
        return Counted.PLAYERS;
    }

    /** Pasa a la siguiente cosa que contar, o a la anterior con {@code step} -1. */
    public static void counted(DeviceView d, int step) {
        Counted[] all = Counted.values();
        Counted next = all[Math.floorMod(counted(d).ordinal() + step, all.length)];
        d.data(WHAT, next == Counted.PLAYERS ? null : next.name());
    }

    /** Si avisa con menos de su número, y no con al menos ese número. */
    public static boolean fewer(DeviceView d) {
        return d.data(FEWER) != null;
    }

    public static void flip(DeviceView d) {
        d.data(FEWER, fewer(d) ? null : "1");
    }

    public static int number(DeviceView d) {
        try {
            return Math.clamp(Integer.parseInt(String.valueOf(d.data(NUMBER))), 1, MAX);
        } catch (NumberFormatException e) { // sin elegir, o tocado a mano
            return 1;
        }
    }

    /** Lo cambia, sin salirse de 1 a {@link #MAX}. */
    public static void number(DeviceView d, int to) {
        int n = Math.clamp(to, 1, MAX);
        d.data(NUMBER, n == 1 ? null : String.valueOf(n));
    }

    /** Lo que contó en su última pasada; -1 si no miró. */
    public int seen(DeviceView d) {
        return seen.getOrDefault(d, -1);
    }

    /** Quita la señal: al pausarlo ya no se tickea y se quedaría dada. */
    public void silence(DeviceView d) {
        signal(d, 0);
    }

    private void signal(DeviceView d, int level) {
        BlockPos at = ((Device) d).pos; // la base crea todos los dispositivos
        if (world.power(at) != level) world.power(at, level);
    }

    @Override public void tick(DeviceView d, long elapsed) {
        long stored = EnergySpec.stored(d);
        long cost = def.world().energy();
        DeviceState next;
        seen.remove(d);
        if (!world.online(d.owner())) {
            next = DeviceState.LOCKED;
        } else if (stored < cost) {
            next = DeviceState.NO_ENERGY;
        } else {
            int n = world.count(counted(d), ((Device) d).pos, def.world().radius(), d.owner());
            seen.put(d, n);
            EnergySpec.setStored(d, stored - cost);
            next = n >= number(d) != fewer(d) ? DeviceState.PROCESSING : DeviceState.OFF;
        }
        signal(d, next == DeviceState.PROCESSING ? SIGNAL : 0);
        if (d.state() != next) d.setState(next);
    }
}
