package com.sack.rpgroll.utilities.energy.generator;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.math.SafeMath;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.BlockFace;

import java.util.function.Predicate;
import java.util.function.Supplier;

/** Panel solar (tipo {@code solar}): sin inventario; produce de día con cielo abierto y sin tormenta. Solo el hilo principal lo tickea. */
public final class SolarPanel implements DeviceType {
    private final BlockDef def;
    private final Supplier<BlockLook> look;
    private final EnergySpec spec;
    private final long rate;
    private final Predicate<DeviceView> sunny;

    public SolarPanel(BlockDef def, EnergyConfig c, Supplier<BlockLook> look) { this(def, c, look, SolarPanel::sunny); }

    SolarPanel(BlockDef def, EnergyConfig c, Supplier<BlockLook> look, Predicate<DeviceView> sunny) {
        EnergyConfig.Tier t = c.tier(def.tier());
        this.def = def;
        this.look = look;
        this.spec = new EnergySpec(t.capacity(), 0, t.transfer(), EnergyRole.PRODUCER, 0);
        this.rate = def.numbers().get("re-per-tick");
        this.sunny = sunny;
    }

    /** Día (0..12000), luz de cielo 15 en el bloque de encima, sin otro portador en la columna y sin tormenta. */
    static boolean sunny(DeviceView d) {
        Location loc = d.location();
        World w = loc.getWorld();
        if (w == null || w.hasStorm()) return false;
        long time = w.getTime();
        return time >= 0 && time < 12_000
                && loc.getBlock().getRelative(BlockFace.UP).getLightFromSky() == 15
                && !underCarrier(w, loc);
    }

    /**
     * La rejilla de los portadores deja pasar la luz: sin esto, una pila de paneles produciría entera.
     * shortcut: cuenta también una rejilla encerada decorativa; mirar el índice si molesta.
     */
    private static boolean underCarrier(World w, Location loc) {
        int x = loc.getBlockX();
        int z = loc.getBlockZ();
        for (int y = w.getHighestBlockYAt(x, z); y > loc.getBlockY(); y--) {
            if (w.getType(x, y, z) == Material.WAXED_COPPER_GRATE) return true;
        }
        return false;
    }

    @Override public String id() { return def.id(); }
    @Override public int tier() { return def.tier(); }
    @Override public int tickInterval() { return 20; }
    @Override public EnergySpec energy() { return spec; }
    @Override public String model(DeviceState s) { return s == DeviceState.ON ? look.get().modelOn() : null; }
    @Override public String itemModel() { return look.get().model(); }

    @Override
    public void tick(DeviceView d, long elapsed) {
        long stored = EnergySpec.stored(d);
        long gain = sunny.test(d)
                ? Math.min(SafeMath.mul(rate, elapsed), SafeMath.sub(spec.capacity(), stored)) : 0;
        if (gain > 0) EnergySpec.setStored(d, SafeMath.add(stored, gain));
        DeviceState next = gain > 0 ? DeviceState.ON : DeviceState.OFF;
        if (d.state() != next) d.setState(next);
    }
}
