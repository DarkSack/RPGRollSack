package com.sack.rpgroll.utilities.fluid;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.block.PumpSpec;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import org.bukkit.Material;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Un bloque {@code pump}: quita fuentes de su zona, de la más cercana a la más lejana, y las mete en su depósito. Trabaja
 * solo con su dueño conectado, porque las protecciones preguntan por un jugador. Solo hilo principal.
 */
public final class PumpType extends OneTankType {
    /** Posiciones que mira en un tick. */
    static final int READS = 512;
    /** Veces que las protecciones le pueden decir que no en un tick: preguntar es lo caro. */
    static final int QUESTIONS = 16;
    private static final int IDLE = 200;

    /** Por dónde va; en memoria: tras un reinicio empieza otra vez por la más cercana. */
    private static final class Scan {
        private int cursor;
        private long wait;
    }

    private final BlockDef def;
    private final EnergySpec energy;
    private final Supplier<BlockLook> look;
    private final Consumer<DeviceView> push;
    private final PumpWorld world;
    private final Map<DeviceView, Scan> scans = new WeakHashMap<>(); // un dispositivo descargado se olvida solo

    public PumpType(BlockDef def, EnergyConfig energy, Supplier<BlockLook> look, Supplier<FluidsConfig> fluids,
                    Supplier<RecipeItems> items, Consumer<DeviceView> push, PumpWorld world) {
        super(def.tanks().get(0), fluids, items);
        EnergyConfig.Tier t = energy.tier(def.tier());
        this.def = def;
        this.energy = new EnergySpec(t.capacity(), t.transfer(), 0, EnergyRole.CONSUMER, 0);
        this.look = look;
        this.push = push;
        this.world = world;
    }

    @Override public String id() { return def.id(); }
    @Override public int tier() { return def.tier(); }
    @Override public boolean essential() { return false; }
    @Override public EnergySpec energy() { return energy; }
    @Override public String model(DeviceState s) { return s == DeviceState.PROCESSING ? look.get().modelOn() : null; }
    @Override public String itemModel() { return look.get().model(); }
    @Override public String menu() { return look.get().menu(); }

    /** Solo lo que saca del mundo: así no cuelga de los conductos de experiencia. */
    @Override public boolean usesFluid(DeviceView d, String fluid) {
        FluidDef f = fluids().get(fluid);
        return f != null && f.block() != null;
    }

    @Override public void tick(DeviceView d, long elapsed) {
        buckets(d);
        DeviceState next = pump(d, scans.computeIfAbsent(d, k -> new Scan()), elapsed);
        if (d.state() != next) d.setState(next);
        push.accept(d); // también parada: llena, es lo que la vacía
    }

    private DeviceState pump(DeviceView d, Scan scan, long elapsed) {
        scan.wait = Math.max(0, scan.wait - elapsed);
        if (!world.online(d.owner())) return DeviceState.LOCKED;
        FluidTanks tank = (FluidTanks) d.fluids();
        if (tank.capacity(0) - tank.amount(0) < Buckets.BUCKET) return DeviceState.OUTPUT_FULL;
        PumpSpec spec = def.pump();
        if (EnergySpec.stored(d) < spec.energy()) return DeviceState.NO_ENERGY;
        // Mientras busca o espera sigue como estaba; si viene de una parada que ya se arregló, en reposo
        DeviceState same = d.state() == DeviceState.PROCESSING || d.state() == DeviceState.NO_INPUT ? d.state() : DeviceState.OFF;
        if (scan.wait > 0) return same;
        BlockPos at = ((Device) d).pos; // la base crea todos los dispositivos
        List<int[]> area = PumpScan.offsets(spec.horizontal(), spec.down());
        int questions = 0;
        for (int i = 0; i < READS && scan.cursor < area.size() && questions < QUESTIONS; i++) {
            int[] o = area.get(scan.cursor++);
            BlockPos p = new BlockPos(at.world(), at.x() + o[0], at.y() + o[1], at.z() + o[2]);
            if (!world.loaded(p)) continue;
            Material source = world.source(p);
            FluidDef fluid = source == null ? null : fluids().byBlock(source);
            if (fluid == null || tank.fillOutput(fluid.id(), Buckets.BUCKET, true) < Buckets.BUCKET) continue;
            if (!world.canBreak(d.owner(), p)) {
                questions++;
                continue;
            }
            world.remove(p);
            tank.fillOutput(fluid.id(), Buckets.BUCKET, false);
            EnergySpec.setStored(d, EnergySpec.stored(d) - spec.energy());
            d.markDirty();
            scan.cursor = 0;
            scan.wait = spec.interval();
            return DeviceState.PROCESSING;
        }
        if (scan.cursor < area.size()) return same;
        scan.cursor = 0;
        scan.wait = IDLE;
        return DeviceState.NO_INPUT;
    }
}
